package com.synota.core.client;

import com.synota.core.SynotaCore;
import com.synota.core.compat.PlayerReviveWaterFix;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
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

    private static volatile boolean skillReflectionInit = false;
    private static volatile Method efPatchGetSkill = null;
    private static volatile Method efContainerGetSkill = null;
    private static volatile Method efContainerSetSkill = null;
    private static volatile Object efSlotComboAttacks = null;
    private static volatile Object efSlotKnockdownWakeup = null;
    private static volatile Object efHolderComboAttacks = null;
    private static volatile Object efHolderKnockdownWakeup = null;
    private static volatile Method efHolderGet = null;

    private static volatile boolean cameraLockReflectionInit = false;
    private static volatile Method efCameraGetInstance = null;
    private static volatile Method efCameraIsLockingOn = null;

    private EpicFightNonCombatHelper() {}

    public static boolean shouldBypassEpicFightControls(Player player) {
        if (player == null) return false;
        if (PlayerReviveWaterFix.isPlayerBleeding(player)) {
            return true;
        }
        return isBypassItem(player.getMainHandItem()) || isBypassItem(player.getOffhandItem());
    }

    /**
     * Guarantees bare hands and mining tools (pickaxes, shovels, hoes) always yield to vanilla
     * block breaking whenever aiming directly at a block without target lock-on, even if
     * Epic Fight's client config had stale/corrupt preferred-item or strategy settings.
     */
    public static boolean shouldYieldToBlockMining(Minecraft mc) {
        if (mc == null || mc.player == null) return false;
        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult) || hit.getType() != HitResult.Type.BLOCK) {
            return false;
        }
        if (isCameraLockingOnTarget()) {
            return false;
        }
        return EpicFightClientTweaks.isMiningToolOrAir(mc.player.getMainHandItem().getItem());
    }

    /**
     * Returns {@code true} if the player's {@code SkillSlots.COMBO_ATTACKS} container is empty.
     * In that degraded state, Epic Fight's {@code ControlEngine.maybeAttack()} would consume
     * vanilla left-click while failing to execute any combo animation, making swords unusable.
     */
    public static boolean isComboAttackSkillMissing(Object playerPatch) {
        if (playerPatch == null || !ModList.get().isLoaded("epicfight")) return false;
        ensureSkillReflection();
        if (efPatchGetSkill == null || efContainerGetSkill == null || efSlotComboAttacks == null) {
            return false;
        }
        try {
            Object container = efPatchGetSkill.invoke(playerPatch, efSlotComboAttacks);
            if (container == null) return true;
            return efContainerGetSkill.invoke(container) == null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Self-heals missing core Epic Fight innate slots ({@code COMBO_ATTACKS} and
     * {@code KNOCKDOWN_WAKEUP}) on the local player patch so melee weapons never stop swinging.
     */
    public static void ensureLocalDefaultSkills(Minecraft mc) {
        if (mc == null || mc.player == null || !ModList.get().isLoaded("epicfight")) return;
        ensureDodgePatchReflection();
        ensureSkillReflection();
        if (efGetEntityPatch == null || efLocalPlayerPatchCls == null
                || efPatchGetSkill == null || efContainerGetSkill == null
                || efContainerSetSkill == null || efHolderGet == null) {
            return;
        }
        try {
            Object patch = efGetEntityPatch.invoke(null, mc.player, efLocalPlayerPatchCls);
            if (patch == null) return;
            restoreSlotIfMissing(patch, efSlotComboAttacks, efHolderComboAttacks, "COMBO_ATTACKS");
            restoreSlotIfMissing(patch, efSlotKnockdownWakeup, efHolderKnockdownWakeup, "KNOCKDOWN_WAKEUP");
        } catch (Throwable ignored) {
        }
    }

    private static void restoreSlotIfMissing(Object patch, Object slot, Object skillHolder, String label) {
        if (slot == null || skillHolder == null) return;
        try {
            Object container = efPatchGetSkill.invoke(patch, slot);
            if (container == null) return;
            if (efContainerGetSkill.invoke(container) == null) {
                Object skill = efHolderGet.invoke(skillHolder);
                if (skill != null) {
                    efContainerSetSkill.invoke(container, skill);
                    SynotaCore.LOGGER.info("[Synota] Restored missing local Epic Fight {} skill slot.", label);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isCameraLockingOnTarget() {
        if (!ModList.get().isLoaded("epicfight")) return false;
        if (!cameraLockReflectionInit) {
            synchronized (EpicFightNonCombatHelper.class) {
                if (!cameraLockReflectionInit) {
                    cameraLockReflectionInit = true;
                    try {
                        Class<?> apiCls = Class.forName("yesman.epicfight.api.client.camera.EpicFightCameraAPI");
                        efCameraGetInstance = apiCls.getMethod("getInstance");
                        efCameraIsLockingOn = apiCls.getMethod("isLockingOnTarget");
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        if (efCameraGetInstance == null || efCameraIsLockingOn == null) return false;
        try {
            Object api = efCameraGetInstance.invoke(null);
            return api != null && Boolean.TRUE.equals(efCameraIsLockingOn.invoke(api));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void ensureSkillReflection() {
        if (skillReflectionInit) return;
        synchronized (EpicFightNonCombatHelper.class) {
            if (skillReflectionInit) return;
            skillReflectionInit = true;
            if (!ModList.get().isLoaded("epicfight")) return;
            try {
                Class<?> playerPatchCls = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
                Class<?> skillSlotIface = Class.forName("yesman.epicfight.skill.SkillSlot");
                Class<?> skillSlotsEnum = Class.forName("yesman.epicfight.skill.SkillSlots");
                Class<?> containerCls = Class.forName("yesman.epicfight.skill.SkillContainer");
                Class<?> skillCls = Class.forName("yesman.epicfight.skill.Skill");
                Class<?> skillsCls = Class.forName("yesman.epicfight.registry.entries.EpicFightSkills");

                efPatchGetSkill = playerPatchCls.getMethod("getSkill", skillSlotIface);
                efContainerGetSkill = containerCls.getMethod("getSkill");
                efContainerSetSkill = containerCls.getMethod("setSkill", skillCls);
                efSlotComboAttacks = skillSlotsEnum.getField("COMBO_ATTACKS").get(null);
                efSlotKnockdownWakeup = skillSlotsEnum.getField("KNOCKDOWN_WAKEUP").get(null);
                efHolderComboAttacks = skillsCls.getField("COMBO_ATTACKS").get(null);
                efHolderKnockdownWakeup = skillsCls.getField("KNOCKDOWN_WAKEUP").get(null);
                if (efHolderComboAttacks != null) {
                    efHolderGet = efHolderComboAttacks.getClass().getMethod("get");
                }
            } catch (Throwable t) {
                SynotaCore.LOGGER.debug("[Synota] Epic Fight local skill reflection unavailable: {}", t.getMessage());
            }
        }
    }

    private static void ensureDodgePatchReflection() {
        if (dodgeReflectionInit) return;
        synchronized (EpicFightNonCombatHelper.class) {
            if (dodgeReflectionInit) return;
            try {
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
            } catch (Throwable ignored) {
            }
            dodgeReflectionInit = true;
        }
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
            ensureDodgePatchReflection();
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
