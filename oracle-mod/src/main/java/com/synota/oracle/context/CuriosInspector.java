package com.synota.oracle.context;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Safely reads equipped Curios accessory slots via cached reflection with ZERO hard dependency on Curios API.
 * Supports Curios 9.x for Minecraft 1.21.1 NeoForge ({@code CuriosApi.getCuriosInventory(LivingEntity)}).
 * Captures compact 1.21.1 Data Component summaries for Reliquified Artifacts, Relics, Reliquary, and
 * Iron's Gems 'n Jewelry accessories so Verity can inspect levels, XP, charges, and toggle states live.
 */
public final class CuriosInspector {
    private static final int MAX_CURIOS_REPORTED = 24;
    private static final int MAX_CURIO_COMPONENT_SUMMARY_LEN = 140;

    private static volatile boolean initialized = false;
    private static Method getCuriosInventoryMethod = null;
    private static Method lazyResolveMethod = null;
    private static Method getCuriosMapMethod = null;
    private static Method getEquippedCuriosMethod = null;
    private static Method getStacksMethod = null;

    private CuriosInspector() {}

    public record EquippedCurio(
            String slotType,
            String itemId,
            String displayName,
            String componentSummary
    ) {
        public EquippedCurio(String slotType, String itemId, String displayName) {
            this(slotType, itemId, displayName, "");
        }
    }

    public static List<EquippedCurio> inspect(ServerPlayer player) {
        ensureInit();
        if (getCuriosInventoryMethod == null) {
            return List.of();
        }

        HolderLookup.Provider registries = player.serverLevel().registryAccess();
        List<EquippedCurio> equipped = new ArrayList<>();
        try {
            Object lazyOpt = getCuriosInventoryMethod.invoke(null, player);
            if (lazyOpt == null) {
                return List.of();
            }
            Object handler = unwrapOptionalOrLazy(lazyOpt);
            if (handler == null) {
                return List.of();
            }

            // Preferred path: getCurios() map gives exact slot type names (ring, charm, belt, necklace, back, etc.)
            if (getCuriosMapMethod != null && getStacksMethod != null) {
                Object mapObj = getCuriosMapMethod.invoke(handler);
                if (mapObj instanceof Map<?, ?> map) {
                    for (Map.Entry<?, ?> entry : map.entrySet()) {
                        if (equipped.size() >= MAX_CURIOS_REPORTED) {
                            break;
                        }
                        String slotName = String.valueOf(entry.getKey());
                        Object stacksHandler = entry.getValue();
                        if (stacksHandler == null) {
                            continue;
                        }
                        Object itemHandlerObj = getStacksMethod.invoke(stacksHandler);
                        if (itemHandlerObj instanceof IItemHandler itemHandler) {
                            collectStacks(slotName, itemHandler, registries, equipped);
                        }
                    }
                    return List.copyOf(equipped);
                }
            }

            // Fallback path: getEquippedCurios() flat IItemHandlerModifiable
            if (getEquippedCuriosMethod != null) {
                Object itemHandlerObj = getEquippedCuriosMethod.invoke(handler);
                if (itemHandlerObj instanceof IItemHandler itemHandler) {
                    collectStacks("curio", itemHandler, registries, equipped);
                }
            }
        } catch (Throwable ignored) {
            // Soft fallback — never fail /ask if Curios version or API differs
        }
        return List.copyOf(equipped);
    }

    private static void collectStacks(
            String slotName,
            IItemHandler handler,
            HolderLookup.Provider registries,
            List<EquippedCurio> out
    ) {
        int slots = Math.min(handler.getSlots(), 32);
        for (int i = 0; i < slots && out.size() < MAX_CURIOS_REPORTED; i++) {
            ItemStack st = handler.getStackInSlot(i);
            if (!st.isEmpty()) {
                ResourceLocation key = BuiltInRegistries.ITEM.getKey(st.getItem());
                String itemId = key != null ? key.toString() : "unknown";
                String compSummary = summarizeCurioComponents(itemId, st, registries);
                out.add(new EquippedCurio(slotName, itemId, st.getHoverName().getString(), compSummary));
            }
        }
    }

    private static String summarizeCurioComponents(String itemId, ItemStack stack, HolderLookup.Provider registries) {
        if (!itemId.startsWith("artifacts:")
                && !itemId.startsWith("relics:")
                && !itemId.startsWith("reliquified_artifacts:")
                && !itemId.startsWith("reliquary:")
                && !itemId.startsWith("irons_jewelry:")) {
            return "";
        }
        try {
            NbtSanitizer.ItemInspection inspected = NbtSanitizer.inspectItem(stack, registries, 220);
            if (inspected == null || inspected.sanitizedNbt() == null || inspected.sanitizedNbt().size() == 0) {
                return "";
            }
            String raw = inspected.sanitizedNbt().toString();
            if (raw.length() > MAX_CURIO_COMPONENT_SUMMARY_LEN) {
                return raw.substring(0, MAX_CURIO_COMPONENT_SUMMARY_LEN) + "...";
            }
            return raw;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static Object unwrapOptionalOrLazy(Object wrapper) throws Exception {
        if (wrapper instanceof Optional<?> opt) {
            return opt.orElse(null);
        }
        if (lazyResolveMethod != null && lazyResolveMethod.getDeclaringClass().isInstance(wrapper)) {
            Object resolved = lazyResolveMethod.invoke(wrapper);
            if (resolved instanceof Optional<?> opt) {
                return opt.orElse(null);
            }
            return resolved;
        }
        return wrapper;
    }

    private static void ensureInit() {
        if (initialized) {
            return;
        }
        synchronized (CuriosInspector.class) {
            if (initialized) {
                return;
            }
            try {
                Class<?> apiClass = Class.forName("top.theillusivec4.curios.api.CuriosApi");
                getCuriosInventoryMethod = apiClass.getMethod("getCuriosInventory", LivingEntity.class);

                Class<?> returnType = getCuriosInventoryMethod.getReturnType();
                if (!Optional.class.isAssignableFrom(returnType)) {
                    try {
                        lazyResolveMethod = returnType.getMethod("resolve");
                    } catch (NoSuchMethodException ignored) {
                        lazyResolveMethod = null;
                    }
                }

                Class<?> handlerClass = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
                try {
                    getCuriosMapMethod = handlerClass.getMethod("getCurios");
                } catch (NoSuchMethodException ignored) {
                    getCuriosMapMethod = null;
                }
                try {
                    getEquippedCuriosMethod = handlerClass.getMethod("getEquippedCurios");
                } catch (NoSuchMethodException ignored) {
                    getEquippedCuriosMethod = null;
                }

                Class<?> stacksHandlerClass = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
                try {
                    getStacksMethod = stacksHandlerClass.getMethod("getStacks");
                } catch (NoSuchMethodException ignored) {
                    getStacksMethod = null;
                }
            } catch (Throwable ignored) {
                getCuriosInventoryMethod = null;
            }
            initialized = true;
        }
    }
}
