package com.synota.core.client;

import com.google.common.collect.ImmutableList;
import com.synota.core.SynotaCore;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Registers a native "Synota Frontier Core -> Graphics & Tweaks" tab inside Embeddium's
 * Options -> Video Settings screen (alongside Embeddium, Oculus, Sodium Dynamic Lights, and
 * Embeddium Extra).
 *
 * <p>Uses reflection + dynamic proxies against Embeddium's public OptionGUIConstructionEvent API
 * so synota_core keeps zero hard compile-time dependencies on client-only rendering mods.
 * Future modpack client toggles (Verity tweaks, SM64 tweaks, HUD options) can be added as
 * additional OptionGroups inside {@link #buildGroups()}.
 */
public final class EmbeddiumSynotaTab {
    private static volatile boolean registered = false;

    private EmbeddiumSynotaTab() {
    }

    /**
     * Mutable backing state for the Synota Video Settings tab.
     */
    private static final class SynotaTabState {
        HardwareGraphicsPresetManager.Preset preset = HardwareGraphicsPresetManager.getCurrentPreset();
        boolean presetDirty = false;
    }

    public static void register() {
        if (registered || !ModList.get().isLoaded("embeddium")) {
            return;
        }
        try {
            Class<?> eventCls = Class.forName("org.embeddedt.embeddium.api.OptionGUIConstructionEvent");
            Class<?> handlerIface = Class.forName("org.embeddedt.embeddium.api.eventbus.EventHandlerRegistrar$Handler");
            Field busField = eventCls.getField("BUS");
            Object bus = busField.get(null);
            Method addListener = bus.getClass().getMethod("addListener", handlerIface);

            Object handlerProxy = Proxy.newProxyInstance(
                    EmbeddiumSynotaTab.class.getClassLoader(),
                    new Class<?>[]{handlerIface},
                    (proxy, method, args) -> {
                        if (method.getDeclaringClass() == Object.class) {
                            return handleObjectMethod(proxy, method, args, "SynotaOptionGuiHandlerProxy");
                        }
                        if ("acceptEvent".equals(method.getName()) && args != null && args.length == 1) {
                            onOptionGuiConstruction(args[0]);
                        }
                        return null;
                    }
            );

            addListener.invoke(bus, handlerProxy);
            registered = true;
            SynotaCore.LOGGER.info("[Synota] Registered native Embeddium Video Settings tab (Graphics & Tweaks).");
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Could not register Embeddium Video Settings tab: {}", t.toString());
        }
    }

    private static void onOptionGuiConstruction(Object event) {
        try {
            Object page = buildSynotaOptionPage();
            if (page == null) {
                return;
            }
            Method addPage = event.getClass().getMethod("addPage", page.getClass());
            addPage.invoke(event, page);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Failed to build Embeddium Synota tab page: {}", t.toString());
        }
    }

    private static Object buildSynotaOptionPage() throws Exception {
        Class<?> optionIdCls = Class.forName("org.embeddedt.embeddium.client.gui.options.OptionIdentifier");
        Class<?> optionPageCls = Class.forName("me.jellysquid.mods.sodium.client.gui.options.OptionPage");

        Method createId = optionIdCls.getMethod("create", String.class, String.class);
        Object pageId = createId.invoke(null, SynotaCore.MOD_ID, "graphics_and_tweaks");

        ImmutableList<Object> groups = buildGroups();
        Constructor<?> pageCtor = optionPageCls.getConstructor(optionIdCls, Component.class, ImmutableList.class);
        return pageCtor.newInstance(pageId, Component.literal("Graphics & Tweaks"), groups);
    }

    private static ImmutableList<Object> buildGroups() throws Exception {
        List<Object> groups = new ArrayList<>();

        // Group 1: Graphics Preset (Low / Medium / High)
        groups.add(buildGraphicsPresetGroup());

        // Future groups (e.g. Verity AI Tweaks, SM64 Tweaks) can be appended here cleanly.
        return ImmutableList.copyOf(groups);
    }

    private static Object buildGraphicsPresetGroup() throws Exception {
        Class<?> optionStorageIface = Class.forName("me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage");
        Class<?> optionImplCls = Class.forName("me.jellysquid.mods.sodium.client.gui.options.OptionImpl");
        Class<?> optionIface = Class.forName("me.jellysquid.mods.sodium.client.gui.options.Option");
        Class<?> optionGroupCls = Class.forName("me.jellysquid.mods.sodium.client.gui.options.OptionGroup");
        Class<?> cyclingControlCls = Class.forName("me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl");
        Class<?> optionImpactCls = Class.forName("me.jellysquid.mods.sodium.client.gui.options.OptionImpact");

        final SynotaTabState state = new SynotaTabState();

        Object storageProxy = Proxy.newProxyInstance(
                EmbeddiumSynotaTab.class.getClassLoader(),
                new Class<?>[]{optionStorageIface},
                (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return handleObjectMethod(proxy, method, args, "SynotaOptionStorageProxy");
                    }
                    String name = method.getName();
                    if ("getData".equals(name)) {
                        return state;
                    }
                    if ("save".equals(name)) {
                        if (state.presetDirty) {
                            state.presetDirty = false;
                            HardwareGraphicsPresetManager.applyPreset(state.preset, true);
                        }
                        return null;
                    }
                    return null;
                }
        );

        Method createOptionBuilder = optionImplCls.getMethod("createBuilder", Class.class, optionStorageIface);
        Object builder = createOptionBuilder.invoke(null, HardwareGraphicsPresetManager.Preset.class, storageProxy);
        Class<?> builderCls = builder.getClass();

        builderCls.getMethod("setId", ResourceLocation.class)
                .invoke(builder, ResourceLocation.tryBuild(SynotaCore.MOD_ID, "graphics_preset"));
        builderCls.getMethod("setName", Component.class)
                .invoke(builder, Component.literal("Graphics Preset"));
        builderCls.getMethod("setTooltip", Component.class)
                .invoke(builder, buildGraphicsPresetTooltip());

        Constructor<?> cyclingCtor = cyclingControlCls.getConstructor(optionIface, Class.class, Component[].class);
        Component[] presetNames = new Component[]{
                Component.literal("Low").withStyle(ChatFormatting.YELLOW),
                Component.literal("Medium").withStyle(ChatFormatting.AQUA),
                Component.literal("High").withStyle(ChatFormatting.GREEN)
        };
        Function<Object, Object> controlFactory = opt -> {
            try {
                return cyclingCtor.newInstance(opt, HardwareGraphicsPresetManager.Preset.class, presetNames);
            } catch (Exception e) {
                throw new RuntimeException("Failed constructing Embeddium CyclingControl for Graphics Preset", e);
            }
        };
        builderCls.getMethod("setControl", Function.class).invoke(builder, controlFactory);

        BiConsumer<SynotaTabState, HardwareGraphicsPresetManager.Preset> setter = (st, val) -> {
            if (val != null) {
                st.preset = val;
                st.presetDirty = true;
            }
        };
        Function<SynotaTabState, HardwareGraphicsPresetManager.Preset> getter = st -> st.preset;
        builderCls.getMethod("setBinding", BiConsumer.class, Function.class).invoke(builder, setter, getter);

        @SuppressWarnings({"unchecked", "rawtypes"})
        Object highImpact = Enum.valueOf((Class<? extends Enum>) optionImpactCls, "HIGH");
        builderCls.getMethod("setImpact", optionImpactCls).invoke(builder, highImpact);

        Object presetOption = builderCls.getMethod("build").invoke(builder);

        Object groupBuilder = optionGroupCls.getMethod("createBuilder").invoke(null);
        Class<?> groupBuilderCls = groupBuilder.getClass();
        groupBuilderCls.getMethod("setId", ResourceLocation.class)
                .invoke(groupBuilder, ResourceLocation.tryBuild(SynotaCore.MOD_ID, "graphics"));
        groupBuilderCls.getMethod("add", optionIface).invoke(groupBuilder, presetOption);
        return groupBuilderCls.getMethod("build").invoke(groupBuilder);
    }

    private static Component buildGraphicsPresetTooltip() {
        HardwareGraphicsPresetManager.Preset rec = HardwareGraphicsPresetManager.getDetectedPreset();
        String gpu = HardwareGraphicsPresetManager.shortenGpuName(HardwareGraphicsPresetManager.getDetectedGpu());

        return Component.literal(
                "Switches Synota's curated visual preset across Oculus shaders, Distant Horizons, Embeddium, and Particular.\n\n"
                        + "Recommended: " + rec.displayName + " (" + gpu + ")\n\n"
                        + "- Low: Shaders OFF, Distant Horizons 96 (Low), fewer particles\n"
                        + "- Medium: MakeUp Ultra Fast shaders, Distant Horizons 128 (Medium)\n"
                        + "- High: Bliss Shaders v2.1.2, Distant Horizons 144 (Medium), full effects\n\n"
                        + "Click Apply to reload shaders and Distant Horizons live."
        );
    }

    private static Object handleObjectMethod(Object proxy, Method method, Object[] args, String label) {
        return switch (method.getName()) {
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> args != null && args.length == 1 && proxy == args[0];
            case "toString" -> label + "@" + Integer.toHexString(System.identityHashCode(proxy));
            default -> null;
        };
    }
}
