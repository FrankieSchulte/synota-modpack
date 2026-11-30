package com.synota.core.client;

import com.synota.core.SynotaCore;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Safe zero-mixin client tweaks for Epic Fight.
 * Forces Epic Fight's targeting outline glow (ClientConfig.packedTargetOutlineColor) to pure white
 * (0xFFFFFFFF), which cannot be selected via Epic Fight's rainbow-only ColorSlider.
 */
@Mod.EventBusSubscriber(modid = SynotaCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EpicFightClientTweaks {
    private static final int PURE_WHITE_ARGB = 0xFFFFFFFF;

    private static volatile boolean reflectionResolved = false;
    private static volatile boolean loggedApplied = false;
    private static Field packedTargetOutlineColorField = null;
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
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (++tickCounter < 20) return;
        tickCounter = 0;
        enforceWhiteTargetGlow();
    }

    public static void enforceWhiteTargetGlow() {
        Field field = resolveColorField();
        if (field == null) return;
        try {
            if (field.getInt(null) != PURE_WHITE_ARGB) {
                field.setInt(null, PURE_WHITE_ARGB);
                if (!loggedApplied) {
                    loggedApplied = true;
                    SynotaCore.LOGGER.info("[Synota] Forced Epic Fight targeting outline glow to pure white (0xFFFFFFFF).");
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static Field resolveColorField() {
        if (reflectionResolved) {
            return packedTargetOutlineColorField;
        }
        synchronized (EpicFightClientTweaks.class) {
            if (reflectionResolved) {
                return packedTargetOutlineColorField;
            }
            reflectionResolved = true;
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
}
