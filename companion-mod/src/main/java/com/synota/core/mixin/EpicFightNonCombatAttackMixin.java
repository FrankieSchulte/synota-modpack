package com.synota.core.mixin;

import com.synota.core.client.EpicFightNonCombatHelper;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents Epic Fight from hijacking left-click attack/mining inputs when:
 * <ul>
 *   <li>Holding items whose controls conflict with Epic Fight's forced battle mode (Scorched Guns
 *       firearms, Farmer's Delight cooking skillets) or while downed/bleeding in PlayerRevive.</li>
 *   <li>Directly targeting a block with bare hands or mining tools (pickaxe/shovel/hoe) without
 *       entity lock-on, guaranteeing players can never be locked out of mining blocks.</li>
 *   <li>The player's {@code COMBO_ATTACKS} skill slot is uninitialized/null, preventing Epic Fight
 *       from consuming left-click without executing any attack.</li>
 * </ul>
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch", remap = false)
public abstract class EpicFightNonCombatAttackMixin {
    @Inject(method = "canPlayAttackAnimation", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$yieldToNonEpicFightItems(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (EpicFightNonCombatHelper.shouldBypassEpicFightControls(mc.player)
                || EpicFightNonCombatHelper.shouldYieldToBlockMining(mc)
                || EpicFightNonCombatHelper.isComboAttackSkillMissing(this)) {
            cir.setReturnValue(false);
        }
    }
}
