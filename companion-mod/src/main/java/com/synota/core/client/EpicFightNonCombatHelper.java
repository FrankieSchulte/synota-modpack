package com.synota.core.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Identifies held items whose left/right-click controls must bypass Epic Fight's forced
 * battle-mode attack/guard interception (Scorched Guns firearms and Farmer's Delight skillets).
 */
public final class EpicFightNonCombatHelper {
    private static final String SCGUNS_GUN_ITEM = "top.ribs.scguns.item.GunItem";
    private static final String FD_SKILLET_ITEM = "vectorwing.farmersdelight.common.item.SkilletItem";

    private EpicFightNonCombatHelper() {}

    public static boolean shouldBypassEpicFightControls(Player player) {
        if (player == null) return false;
        return isBypassItem(player.getMainHandItem()) || isBypassItem(player.getOffhandItem());
    }

    public static boolean isBypassItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (isInstanceOfClassName(item.getClass(), SCGUNS_GUN_ITEM)) {
            return true;
        }
        if (isInstanceOfClassName(item.getClass(), FD_SKILLET_ITEM)) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (id != null && "farmersdelight".equals(id.getNamespace()) && id.getPath().contains("skillet")) {
            return true;
        }
        return false;
    }

    private static boolean isInstanceOfClassName(Class<?> cls, String targetName) {
        Class<?> cur = cls;
        while (cur != null && cur != Object.class) {
            if (targetName.equals(cur.getName())) {
                return true;
            }
            cur = cur.getSuperclass();
        }
        return false;
    }
}
