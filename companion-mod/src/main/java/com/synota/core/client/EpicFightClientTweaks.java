package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Safe zero-mixin client tweaks & leak guard for Epic Fight:
 * 1. Forces Epic Fight's targeting outline glow (ClientConfig.packedTargetOutlineColor) to pure white
 *    (0xFFFFFFFF), which cannot be selected via Epic Fight's rainbow-only ColorSlider.
 * 2. Keeps ClientConfig.combatPreferredItems free of bare hand (Items.AIR) and mining tools so
 *    Epic Fight's ADAPTIVE mode always lets players punch/mine blocks when aiming at a block while
 *    still triggering full Epic Fight combat animations when aiming at mobs or swinging in air.
 * 3. Applies a clean, non-leaking client-side vanilla white glowing outline fallback (shared flag 6)
 *    on the currently targeted living mob whenever Epic Fight's shouldHighlightTarget returns false
 *    (e.g. Creepers, modded mobs without an EntityPatch, or while holding non-preferred items),
 *    while respecting enableTargetEntityGuide, SM64 dimension, and server-applied MobEffects.GLOWING.
 * 4. Prunes dead/respawned LocalPlayerPatch entries from SoftBodyTranslatable.TRACKING_SIMULATION_SUBJECTS
 *    to prevent pinning old LocalPlayer instances across respawns, dimension switches, and logouts.
 */
@EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
public final class EpicFightClientTweaks {
    private static final int PURE_WHITE_ARGB = 0xFFFFFFFF;
    private static final int SHARED_FLAG_GLOWING = 6;
    private static final double FALLBACK_TARGET_RANGE_SQ = 16.0 * 16.0;
    private static final String MARIO64_NAMESPACE = "mario64_dimension";

    private static volatile boolean colorReflectionResolved = false;
    private static volatile boolean loggedColorApplied = false;
    private static Field packedTargetOutlineColorField = null;
    private static Field combatPreferredItemsField = null;
    private static Field enableTargetEntityGuideField = null;
    private static Field playerBehaviorStrategyField = null;
    private static Object adaptiveStrategyConstant = null;
    private static volatile boolean loggedPreferredItemsApplied = false;
    private static volatile boolean loggedAdaptiveEnforced = false;

    private static volatile boolean cameraApiResolved = false;
    private static Method cameraGetInstanceMethod = null;
    private static Method cameraGetFocusingEntityMethod = null;
    private static Field cameraFocusingEntityField = null;
    private static Method cameraShouldHighlightTargetMethod = null;

    private static volatile boolean sharedFlagResolved = false;
    private static Method entitySetSharedFlagMethod = null;

    private static LivingEntity fallbackGlowTarget = null;

    private static volatile boolean softBodyReflectionResolved = false;
    private static volatile boolean loggedSoftBodyPrune = false;
    private static List<?> softBodyTrackingList = null;
    private static final Map<Class<?>, Optional<Method>> getOriginalMethodCache = new ConcurrentHashMap<>();

    private static int tickCounter = 0;

    private EpicFightClientTweaks() {}

    @EventBusSubscriber(modid = SynotaCore.MOD_ID, value = Dist.CLIENT)
    public static final class ModBusEvents {
        private ModBusEvents() {}

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                enforceWhiteTargetGlow();
                ensureCombatPreferredItemsPopulated();
            });
        }

        @SubscribeEvent
        public static void onConfigLoading(ModConfigEvent.Loading event) {
            enforceWhiteTargetGlow();
            ensureCombatPreferredItemsPopulated();
        }

        @SubscribeEvent
        public static void onConfigReloading(ModConfigEvent.Reloading event) {
            enforceWhiteTargetGlow();
            ensureCombatPreferredItemsPopulated();
        }
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clearFallbackGlowTarget();
        pruneSoftBodyTrackingSubjects(true);
    }

    @SubscribeEvent
    public static void onClientClone(ClientPlayerNetworkEvent.Clone event) {
        clearFallbackGlowTarget();
        pruneSoftBodyTrackingSubjects(false);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        updateFallbackTargetHighlight();

        tickCounter++;
        if (tickCounter % 20 == 0) {
            enforceWhiteTargetGlow();
            ensureCombatPreferredItemsPopulated();
            EpicFightNonCombatHelper.ensureLocalDefaultSkills(Minecraft.getInstance());
        }
        if (tickCounter >= 100) {
            tickCounter = 0;
            pruneSoftBodyTrackingSubjects(false);
        }
    }

    public static void enforceWhiteTargetGlow() {
        resolveClientConfigFields();
        Field field = packedTargetOutlineColorField;
        if (field == null) return;
        try {
            if (field.getInt(null) != PURE_WHITE_ARGB) {
                field.setInt(null, PURE_WHITE_ARGB);
                if (!loggedColorApplied) {
                    loggedColorApplied = true;
                    SynotaCore.LOGGER.info("[Synota] Forced Epic Fight targeting outline glow to pure white (0xFFFFFFFF).");
                }
            }
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings("unchecked")
    public static void ensureCombatPreferredItemsPopulated() {
        // 1. Keep Epic Fight's playerBehaviorStrategy on ADAPTIVE: our server locks
        //    canSwitchPlayerMode=false & initialMode=EPICFIGHT, so SWITCHING_MODE permanently
        //    blocks mining any block in LocalPlayerPatch.canPlayAttackAnimation().
        // 2. Keep bare hand (Items.AIR) and mining tools (pickaxe/shovel/hoe) out of
        //    ClientConfig.combatCategorizedItems (21.17+) / combatPreferredItems (20.x) so
        //    ADAPTIVE mode always lets players mine blocks when aiming at a block while still
        //    playing full Epic Fight combat animations when fighting mobs or swinging in air.
        resolveClientConfigFields();
        Field strategyField = playerBehaviorStrategyField;
        Object adaptive = adaptiveStrategyConstant;
        if (strategyField != null && adaptive != null) {
            try {
                if (strategyField.get(null) != adaptive) {
                    strategyField.set(null, adaptive);
                    if (!loggedAdaptiveEnforced) {
                        loggedAdaptiveEnforced = true;
                        SynotaCore.LOGGER.info("[Synota] Enforced Epic Fight playerBehaviorStrategy = ADAPTIVE so block mining stays unlocked in Epic Fight mode.");
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        Field field = combatPreferredItemsField;
        if (field == null) return;
        try {
            Object cur = field.get(null);
            if (cur instanceof Collection<?> col) {
                boolean hasBlocked = false;
                for (Object o : col) {
                    if (o instanceof Item it && isMiningToolOrAir(it)) {
                        hasBlocked = true;
                        break;
                    }
                }
                if (hasBlocked) {
                    try {
                        ((Collection<Item>) col).removeIf(EpicFightClientTweaks::isMiningToolOrAir);
                    } catch (UnsupportedOperationException ignored) {
                        if (!Modifier.isFinal(field.getModifiers())) {
                            Set<Item> copy = new HashSet<>();
                            for (Object o : col) {
                                if (o instanceof Item it && !isMiningToolOrAir(it)) {
                                    copy.add(it);
                                }
                            }
                            field.set(null, copy);
                        }
                    }
                    if (!loggedPreferredItemsApplied) {
                        loggedPreferredItemsApplied = true;
                        SynotaCore.LOGGER.info("[Synota] Stripped empty hand and mining tools from Epic Fight combatCategorizedItems so block punching & mining work cleanly in ADAPTIVE mode.");
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isMiningToolOrAir(Item item) {
        return item == null
                || item == Items.AIR
                || item instanceof PickaxeItem
                || item instanceof ShovelItem
                || item instanceof HoeItem;
    }

    /**
     * Applies a clean client-side pure-white glowing outline to the currently aimed/focused non-player
     * LivingEntity when Epic Fight's own shouldHighlightTarget returns false (e.g. modded mobs without
     * an Epic Fight EntityPatch, or while holding non-weapon items).
     */
    private static void updateFallbackTargetHighlight() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            clearFallbackGlowTarget();
            return;
        }
        if (ModList.get().isLoaded("retro64")
                && MARIO64_NAMESPACE.equals(mc.level.dimension().location().getNamespace())) {
            clearFallbackGlowTarget();
            return;
        }
        if (!isTargetGuideEnabled()) {
            clearFallbackGlowTarget();
            return;
        }

        // Drop reference immediately if previously highlighted mob died, despawned, or left this level
        if (fallbackGlowTarget != null
                && (!fallbackGlowTarget.isAlive() || fallbackGlowTarget.isRemoved() || fallbackGlowTarget.level() != mc.level)) {
            fallbackGlowTarget = null;
        }

        LivingEntity target = resolveCurrentTargetEntity(mc, player);
        if (target == null || isEpicFightHighlighting(target)) {
            clearFallbackGlowTarget();
            return;
        }

        if (target != fallbackGlowTarget) {
            clearFallbackGlowTarget();
            // Never adopt an entity that already has server-driven glowing (e.g. Hunter's Mark / Spectral Arrow)
            if (!target.isCurrentlyGlowing()) {
                setClientGlowingFlag(target, true);
                fallbackGlowTarget = target;
            }
        } else if (!target.isCurrentlyGlowing()) {
            // Re-assert client glowing bit if an entity metadata sync cleared it while still aimed at
            setClientGlowingFlag(target, true);
        }
    }

    private static LivingEntity resolveCurrentTargetEntity(Minecraft mc, LocalPlayer player) {
        Entity candidate = getEpicFightFocusingEntity();
        if (candidate == null) {
            candidate = mc.crosshairPickEntity;
        }
        if (!(candidate instanceof LivingEntity living)) return null;
        if (!living.isAlive() || living.isRemoved() || living == player || living instanceof Player) return null;
        if (living.isInvisible()) return null;
        if (living.distanceToSqr(player) > FALLBACK_TARGET_RANGE_SQ) return null;
        return living;
    }

    private static void clearFallbackGlowTarget() {
        LivingEntity prev = fallbackGlowTarget;
        fallbackGlowTarget = null;
        if (prev != null && !prev.isRemoved() && !prev.hasEffect(MobEffects.GLOWING)) {
            setClientGlowingFlag(prev, false);
        }
    }

    private static boolean isTargetGuideEnabled() {
        resolveClientConfigFields();
        Field f = enableTargetEntityGuideField;
        if (f == null) return true;
        try {
            return f.getBoolean(null);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static Entity getEpicFightFocusingEntity() {
        resolveCameraApi();
        if (cameraGetInstanceMethod == null) return null;
        try {
            Object api = cameraGetInstanceMethod.invoke(null);
            if (api == null) return null;
            Object focused = null;
            if (cameraGetFocusingEntityMethod != null) {
                focused = cameraGetFocusingEntityMethod.invoke(api);
            } else if (cameraFocusingEntityField != null) {
                focused = cameraFocusingEntityField.get(api);
            }
            return focused instanceof Entity e ? e : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isEpicFightHighlighting(Entity target) {
        resolveCameraApi();
        if (cameraGetInstanceMethod == null || cameraShouldHighlightTargetMethod == null) {
            return false;
        }
        try {
            Object api = cameraGetInstanceMethod.invoke(null);
            if (api == null) return false;
            return Boolean.TRUE.equals(cameraShouldHighlightTargetMethod.invoke(api, target));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void setClientGlowingFlag(Entity entity, boolean glowing) {
        Method m = resolveSetSharedFlagMethod();
        if (m == null) return;
        try {
            m.invoke(entity, SHARED_FLAG_GLOWING, glowing);
        } catch (Throwable ignored) {
        }
    }

    private static Method resolveSetSharedFlagMethod() {
        if (sharedFlagResolved) {
            return entitySetSharedFlagMethod;
        }
        synchronized (EpicFightClientTweaks.class) {
            if (sharedFlagResolved) {
                return entitySetSharedFlagMethod;
            }
            sharedFlagResolved = true;
            try {
                Method m = Entity.class.getDeclaredMethod("setSharedFlag", int.class, boolean.class);
                m.setAccessible(true);
                entitySetSharedFlagMethod = m;
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Could not resolve Entity.setSharedFlag: {}", t.getMessage());
            }
            return entitySetSharedFlagMethod;
        }
    }

    private static void resolveCameraApi() {
        if (cameraApiResolved) return;
        synchronized (EpicFightClientTweaks.class) {
            if (cameraApiResolved) return;
            cameraApiResolved = true;
            if (!ModList.get().isLoaded("epicfight")) return;
            try {
                Class<?> apiCls = Class.forName("yesman.epicfight.api.client.camera.EpicFightCameraAPI");
                cameraGetInstanceMethod = apiCls.getMethod("getInstance");
                try {
                    cameraGetFocusingEntityMethod = apiCls.getMethod("getFocusingEntity");
                } catch (NoSuchMethodException ignored) {
                    try {
                        Field f = apiCls.getDeclaredField("focusingEntity");
                        f.setAccessible(true);
                        cameraFocusingEntityField = f;
                    } catch (Throwable ignored2) {
                    }
                }
                try {
                    cameraShouldHighlightTargetMethod = apiCls.getMethod("shouldHighlightTarget", Entity.class);
                } catch (NoSuchMethodException ignored) {
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] EpicFightCameraAPI reflection unavailable: {}", t.getMessage());
            }
        }
    }

    public static void pruneSoftBodyTrackingSubjects(boolean clearAll) {
        List<?> list = resolveSoftBodyTrackingList();
        if (list == null || list.isEmpty()) return;
        try {
            int before = list.size();
            if (clearAll) {
                list.clear();
            } else {
                LocalPlayer activePlayer = Minecraft.getInstance().player;
                list.removeIf(subject -> isStaleSoftBodySubject(subject, activePlayer));
            }
            int removed = before - list.size();
            if (removed > 0 && !loggedSoftBodyPrune) {
                loggedSoftBodyPrune = true;
                SynotaCore.LOGGER.info("[Synota] Pruned {} stale Epic Fight SoftBodyTranslatable tracking subject(s).", removed);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isStaleSoftBodySubject(Object subject, LocalPlayer activePlayer) {
        if (subject == null) return true;
        Optional<Method> getOriginalOpt = resolveGetOriginalMethod(subject.getClass());
        if (getOriginalOpt.isEmpty()) {
            // Non-entity cloth simulation subject without getOriginal(); leave untouched
            return false;
        }
        try {
            Object original = getOriginalOpt.get().invoke(subject);
            if (original == null) {
                return true;
            }
            if (original instanceof Entity entity) {
                if (entity.isRemoved()) {
                    return true;
                }
                if (entity instanceof LocalPlayer lp && lp != activePlayer) {
                    return true;
                }
                if (activePlayer != null
                        && entity instanceof Player p
                        && p != activePlayer
                        && p.getUUID().equals(activePlayer.getUUID())) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static Optional<Method> resolveGetOriginalMethod(Class<?> cls) {
        return getOriginalMethodCache.computeIfAbsent(cls, c -> {
            try {
                Method m = c.getMethod("getOriginal");
                return Optional.of(m);
            } catch (Throwable ignored) {
                return Optional.empty();
            }
        });
    }

    private static void resolveClientConfigFields() {
        if (colorReflectionResolved) {
            return;
        }
        synchronized (EpicFightClientTweaks.class) {
            if (colorReflectionResolved) {
                return;
            }
            colorReflectionResolved = true;
            if (!ModList.get().isLoaded("epicfight")) {
                return;
            }
            try {
                Class<?> cfgCls = Class.forName("yesman.epicfight.config.ClientConfig");

                Field colorF = findStaticField(cfgCls, "packedTargetOutlineColor");
                if (colorF != null && colorF.getType() == int.class) {
                    packedTargetOutlineColorField = colorF;
                }

                // Epic Fight 21.17+ renamed combatPreferredItems -> combatCategorizedItems
                Field prefF = findStaticField(cfgCls, "combatCategorizedItems");
                if (prefF == null) {
                    prefF = findStaticField(cfgCls, "combatPreferredItems");
                }
                if (prefF != null && Collection.class.isAssignableFrom(prefF.getType())) {
                    combatPreferredItemsField = prefF;
                }

                Field strategyF = findStaticField(cfgCls, "playerBehaviorStrategy");
                if (strategyF != null && strategyF.getType().isEnum()) {
                    Object[] constants = strategyF.getType().getEnumConstants();
                    if (constants != null) {
                        for (Object c : constants) {
                            if (c instanceof Enum<?> e && "ADAPTIVE".equals(e.name())) {
                                playerBehaviorStrategyField = strategyF;
                                adaptiveStrategyConstant = e;
                                break;
                            }
                        }
                    }
                }

                Field guideF = findStaticField(cfgCls, "enableTargetEntityGuide");
                if (guideF != null && guideF.getType() == boolean.class) {
                    enableTargetEntityGuideField = guideF;
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Epic Fight ClientConfig fields unavailable: {}", t.getMessage());
            }
        }
    }

    private static Field findStaticField(Class<?> cls, String name) {
        try {
            Field f;
            try {
                f = cls.getField(name);
            } catch (NoSuchFieldException ignored) {
                f = cls.getDeclaredField(name);
                f.setAccessible(true);
            }
            return Modifier.isStatic(f.getModifiers()) ? f : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static List<?> resolveSoftBodyTrackingList() {
        if (softBodyReflectionResolved) {
            return softBodyTrackingList;
        }
        synchronized (EpicFightClientTweaks.class) {
            if (softBodyReflectionResolved) {
                return softBodyTrackingList;
            }
            softBodyReflectionResolved = true;
            if (!ModList.get().isLoaded("epicfight")) {
                return null;
            }
            try {
                Class<?> sbtCls = Class.forName("yesman.epicfight.api.client.model.SoftBodyTranslatable");
                Field f = findStaticField(sbtCls, "TRACKING_SIMULATION_SUBJECTS");
                if (f != null && f.get(null) instanceof List<?> list) {
                    softBodyTrackingList = list;
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Epic Fight SoftBodyTranslatable.TRACKING_SIMULATION_SUBJECTS not found: {}", t.getMessage());
            }
            return softBodyTrackingList;
        }
    }
}
