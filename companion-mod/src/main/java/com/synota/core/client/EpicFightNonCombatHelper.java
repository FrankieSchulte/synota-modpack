package com.synota.core.client;

import com.synota.core.compat.PlayerReviveWaterFix;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Identifies held items or player states whose left/right-click controls must bypass Epic Fight's
 * forced battle-mode attack/guard interception (Scorched Guns firearms, Farmer's Delight skillets,
 * and downed/bleeding players in PlayerRevive).
 */
public final class EpicFightNonCombatHelper {
    private static final String SCGUNS_GUN_ITEM = "top.ribs.scguns.item.GunItem";
    private static final String ORBITAL_RAILGUN_ITEM = "io.github.mishkis.orbital_railgun.item.OrbitalRailgunItem";
    private static final String FD_SKILLET_ITEM = "vectorwing.farmersdelight.common.item.SkilletItem";
    private static final String EPICFIGHT_DODGE_ANIM = "yesman.epicfight.api.animation.types.DodgeAnimation";

    private static volatile boolean dodgeReflectionInit = false;
    private static volatile Method efGetEntityPatch = null;
    private static volatile Class<?> efLocalPlayerPatchCls = null;
    private static volatile Method efGetAnimator = null;
    private static volatile Field efBaseLayerField = null;
    private static volatile Field efAnimPlayerField = null;
    private static volatile Method efGetRealAnimation = null;
    private static volatile Method efAccessorGet = null;

    private EpicFightNonCombatHelper() {}

    public static boolean shouldBypassEpicFightControls(Player player) {
        if (player == null) return false;
        if (PlayerReviveWaterFix.isPlayerBleeding(player)) {
            return true;
        }
        return isBypassItem(player.getMainHandItem()) || isBypassItem(player.getOffhandItem());
    }

    /**
     * Returns {@code true} when either hand holds a firearm/custom-rendered ranged item whose
     * dedicated first-person renderer (e.g. Scorched Guns' {@code GunRenderingHandler} on
     * {@code RenderHandEvent}, or Orbital Railgun) would be suppressed or clipped by Epic Fight's
     * animated {@code FirstPersonRenderer}.
     */
    public static boolean shouldUseVanillaFirstPersonHand(Player player) {
        if (player == null) return false;
        return isCustomFirstPersonHandItem(player.getMainHandItem())
                || isCustomFirstPersonHandItem(player.getOffhandItem());
    }

    public static boolean isCustomFirstPersonHandItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        return isInstanceOfClassName(item.getClass(), SCGUNS_GUN_ITEM)
                || isInstanceOfClassName(item.getClass(), ORBITAL_RAILGUN_ITEM);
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

    /**
     * Returns {@code true} when the local player is currently executing an Epic Fight
     * {@code DodgeAnimation} (roll / step / addon dodge), used to keep the first-person camera
     * eye height steady instead of plunging to the floor when the roll hitbox shrinks.
     */
    public static boolean isPlayingDodgeAnimation(Player player) {
        if (player == null || !ModList.get().isLoaded("epicfight")) {
            return false;
        }
        try {
            if (!dodgeReflectionInit) {
                synchronized (EpicFightNonCombatHelper.class) {
                    if (!dodgeReflectionInit) {
                        Class<?> capsCls = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
                        Class<?> lppCls = Class.forName("yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                        Class<?> lepCls = Class.forName("yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch");
                        Class<?> caCls = Class.forName("yesman.epicfight.api.client.animation.ClientAnimator");
                        Class<?> layerCls = Class.forName("yesman.epicfight.api.client.animation.Layer");
                        Class<?> apCls = Class.forName("yesman.epicfight.api.animation.AnimationPlayer");
                        Class<?> aaCls = Class.forName("yesman.epicfight.api.asset.AssetAccessor");

                        efGetEntityPatch = capsCls.getMethod("getEntityPatch", Entity.class, Class.class);
                        efLocalPlayerPatchCls = lppCls;
                        efGetAnimator = lepCls.getMethod("getAnimator");
                        efBaseLayerField = caCls.getField("baseLayer");
                        efAnimPlayerField = layerCls.getField("animationPlayer");
                        efGetRealAnimation = apCls.getMethod("getRealAnimation");
                        efAccessorGet = aaCls.getMethod("get");
                        dodgeReflectionInit = true;
                    }
                }
            }
            if (efGetEntityPatch == null || efLocalPlayerPatchCls == null) {
                return false;
            }
            Object patch = efGetEntityPatch.invoke(null, player, efLocalPlayerPatchCls);
            if (patch == null) return false;
            Object animator = efGetAnimator.invoke(patch);
            if (animator == null) return false;
            Object baseLayer = efBaseLayerField.get(animator);
            if (baseLayer == null) return false;
            Object animPlayer = efAnimPlayerField.get(baseLayer);
            if (animPlayer == null) return false;
            Object accessor = efGetRealAnimation.invoke(animPlayer);
            if (accessor == null) return false;
            Object anim = efAccessorGet.invoke(accessor);
            if (anim == null) return false;
            return isInstanceOfClassName(anim.getClass(), EPICFIGHT_DODGE_ANIM);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
