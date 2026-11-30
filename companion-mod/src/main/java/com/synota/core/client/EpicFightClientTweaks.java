package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Safe zero-mixin client tweaks & leak guard for Epic Fight:
 * 1. Forces Epic Fight's targeting outline glow (ClientConfig.packedTargetOutlineColor) to pure white
 *    (0xFFFFFFFF), which cannot be selected via Epic Fight's rainbow-only ColorSlider.
 * 2. Ensures white target highlighting works on ALL living mobs (including Creepers & modded mobs
 *    without Epic Fight EntityPatch) via two layers:
 *    - Populates ClientConfig.combatPreferredItems with empty hand + all registered combat weapons/tools
 *      so Epic Fight's native shouldHighlightTarget passes for Creepers & all Epic-Fight-patched mobs.
 *    - Applies a clean, non-leaking client-side vanilla white glowing outline fallback (shared flag 6)
 *      on the currently targeted living mob whenever Epic Fight's shouldHighlightTarget returns false
 *      (e.g. modded mobs without an EntityPatch), while respecting enableTargetEntityGuide, SM64
 *      dimension, and server-applied MobEffects.GLOWING (Hunter's Mark / Spectral Arrows).
 * 3. Prunes dead/respawned LocalPlayerPatch entries from SoftBodyTranslatable.TRACKING_SIMULATION_SUBJECTS
 *    to prevent pinning old LocalPlayer instances across respawns, dimension switches, and logouts.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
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
    private static volatile boolean loggedPreferredItemsApplied = false;
    private static Set<Item> cachedCombatItems = null;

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

    @Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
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
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        updateFallbackTargetHighlight();

        tickCounter++;
        if (tickCounter % 20 == 0) {
            enforceWhiteTargetGlow();
            ensureCombatPreferredItemsPopulated();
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
        resolveClientConfigFields();
        Field field = combatPreferredItemsField;
        if (field == null) return;
        try {
            Object cur = field.get(null);
            if (cur instanceof Collection<?> col && col.contains(Items.AIR) && col.size() >= 16) {
                return;
            }
            Set<Item> combatItems = getOrBuildCombatItems();
            if (combatItems.isEmpty()) return;

            if (cur instanceof Collection<?> existing) {
                try {
                    Collection<Item> mutable = (Collection<Item>) existing;
                    mutable.addAll(combatItems);
                    logPreferredItemsOnce(mutable.size());
                    return;
                } catch (UnsupportedOperationException ignored) {
                    // Fall through to replace static field if Epic Fight backed it with an immutable collection
                }
            }
            if (!Modifier.isFinal(field.getModifiers())) {
                Collection<Item> replacement = Set.class.isAssignableFrom(field.getType())
                        ? new HashSet<>(combatItems)
                        : new ArrayList<>(combatItems);
                field.set(null, replacement);
                logPreferredItemsOnce(replacement.size());
            }
        } catch (Throwable ignored) {
        }
    }

    private static void logPreferredItemsOnce(int count) {
        if (!loggedPreferredItemsApplied) {
            loggedPreferredItemsApplied = true;
            SynotaCore.LOGGER.info("[Synota] Populated Epic Fight combatPreferredItems with {} items (including empty hand) for reliable target highlighting.", count);
        }
    }

    private static Set<Item> getOrBuildCombatItems() {
        if (cachedCombatItems != null) {
            return cachedCombatItems;
        }
        Set<Item> items = new HashSet<>();
        items.add(Items.AIR);
        for (Item item : ForgeRegistries.ITEMS.getValues()) {
            if (item == null || item == Items.AIR) continue;
            if (isCombatPreferredCandidate(item)) {
                items.add(item);
            }
        }
        cachedCombatItems = items;
        return items;
    }

    private static boolean isCombatPreferredCandidate(Item item) {
        if (item instanceof TieredItem
                || item instanceof ProjectileWeaponItem
                || item instanceof TridentItem
                || item instanceof ShieldItem) {
            return true;
        }
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(item);
        if (rl == null) return false;
        String path = rl.getPath().toLowerCase(Locale.ROOT);
        return path.contains("sword")
                || path.contains("axe")
                || path.contains("hammer")
                || path.contains("spear")
                || path.contains("halberd")
                || path.contains("glaive")
                || path.contains("scythe")
                || path.contains("dagger")
                || path.contains("knife")
                || path.contains("katana")
                || path.contains("tachi")
                || path.contains("blade")
                || path.contains("mace")
                || path.contains("club")
                || path.contains("flail")
                || path.contains("whip")
                || path.contains("rapier")
                || path.contains("saber")
                || path.contains("sabre")
                || path.contains("lance")
                || path.contains("pike")
                || path.contains("cleaver")
                || path.contains("staff")
                || path.contains("wand")
                || path.contains("scepter")
                || path.contains("spellbook")
                || path.contains("spell_book")
                || path.contains("grimoire")
                || path.contains("tome")
                || path.contains("gun")
                || path.contains("pistol")
                || path.contains("rifle")
                || path.contains("cannon")
                || path.contains("bow")
                || path.contains("gauntlet")
                || path.contains("claw")
                || path.contains("knuckle")
                || path.contains("chakram")
                || path.contains("shuriken");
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
        if (MARIO64_NAMESPACE.equals(mc.level.dimension().location().getNamespace())) {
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
                entitySetSharedFlagMethod = ObfuscationReflectionHelper.findMethod(
                        Entity.class, "m_20115_", int.class, boolean.class
                );
            } catch (Throwable ignored) {
                try {
                    Method m = Entity.class.getDeclaredMethod("setSharedFlag", int.class, boolean.class);
                    m.setAccessible(true);
                    entitySetSharedFlagMethod = m;
                } catch (Throwable t) {
                    SynotaCore.LOGGER.debug("[Synota] Could not resolve Entity.setSharedFlag: {}", t.getMessage());
                }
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

                Field prefF = findStaticField(cfgCls, "combatPreferredItems");
                if (prefF != null && Collection.class.isAssignableFrom(prefF.getType())) {
                    combatPreferredItemsField = prefF;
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
