package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Safe zero-mixin client tweaks & leak guard for Epic Fight:
 * 1. Forces Epic Fight's targeting outline glow (ClientConfig.packedTargetOutlineColor) to pure white
 *    (0xFFFFFFFF), which cannot be selected via Epic Fight's rainbow-only ColorSlider.
 * 2. Prunes dead/respawned LocalPlayerPatch entries from SoftBodyTranslatable.TRACKING_SIMULATION_SUBJECTS
 *    to prevent pinning old LocalPlayer instances across respawns, dimension switches, and logouts.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EpicFightClientTweaks {
    private static final int PURE_WHITE_ARGB = 0xFFFFFFFF;

    private static volatile boolean colorReflectionResolved = false;
    private static volatile boolean loggedColorApplied = false;
    private static Field packedTargetOutlineColorField = null;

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
            event.enqueueWork(EpicFightClientTweaks::enforceWhiteTargetGlow);
        }

        @SubscribeEvent
        public static void onConfigLoading(ModConfigEvent.Loading event) {
            enforceWhiteTargetGlow();
        }

        @SubscribeEvent
        public static void onConfigReloading(ModConfigEvent.Reloading event) {
            enforceWhiteTargetGlow();
        }
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        pruneSoftBodyTrackingSubjects(true);
    }

    @SubscribeEvent
    public static void onClientClone(ClientPlayerNetworkEvent.Clone event) {
        pruneSoftBodyTrackingSubjects(false);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tickCounter++;
        if (tickCounter % 20 == 0) {
            enforceWhiteTargetGlow();
        }
        if (tickCounter >= 100) {
            tickCounter = 0;
            pruneSoftBodyTrackingSubjects(false);
        }
    }

    public static void enforceWhiteTargetGlow() {
        Field field = resolveColorField();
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

    private static Field resolveColorField() {
        if (colorReflectionResolved) {
            return packedTargetOutlineColorField;
        }
        synchronized (EpicFightClientTweaks.class) {
            if (colorReflectionResolved) {
                return packedTargetOutlineColorField;
            }
            colorReflectionResolved = true;
            if (!ModList.get().isLoaded("epicfight")) {
                return null;
            }
            try {
                Class<?> cfgCls = Class.forName("yesman.epicfight.config.ClientConfig");
                Field f;
                try {
                    f = cfgCls.getField("packedTargetOutlineColor");
                } catch (NoSuchFieldException ignored) {
                    f = cfgCls.getDeclaredField("packedTargetOutlineColor");
                    f.setAccessible(true);
                }
                if (f.getType() == int.class && Modifier.isStatic(f.getModifiers())) {
                    packedTargetOutlineColorField = f;
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Epic Fight ClientConfig.packedTargetOutlineColor not found: {}", t.getMessage());
            }
            return packedTargetOutlineColorField;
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
                Field f;
                try {
                    f = sbtCls.getField("TRACKING_SIMULATION_SUBJECTS");
                } catch (NoSuchFieldException ignored) {
                    f = sbtCls.getDeclaredField("TRACKING_SIMULATION_SUBJECTS");
                    f.setAccessible(true);
                }
                if (Modifier.isStatic(f.getModifiers()) && f.get(null) instanceof List<?> list) {
                    softBodyTrackingList = list;
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Epic Fight SoftBodyTranslatable.TRACKING_SIMULATION_SUBJECTS not found: {}", t.getMessage());
            }
            return softBodyTrackingList;
        }
    }
}
