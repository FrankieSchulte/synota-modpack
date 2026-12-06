package com.synota.core.mixin;

import com.synota.core.client.EpicFightNonCombatHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the first-person camera eye height steady while performing an Epic Fight roll/dodge.
 *
 * <p>Epic Fight's {@code DodgeAnimation} shrinks the player's bounding box height (e.g. down to
 * {@code 0.6} blocks for rolls), which causes vanilla {@link Camera#tick()} to plunge the
 * first-person camera toward the floor and snap back up. Skipping eye-height interpolation in
 * first person during a dodge preserves server-side dodge hitboxes while keeping the player's view
 * completely steady and easy to track.
 */
@Mixin(Camera.class)
public abstract class EpicFightSteadyRollEyeHeightMixin {
    @Shadow
    private Entity entity;

    @Shadow
    private boolean detached;

    @Shadow
    private float eyeHeight;

    @Shadow
    private float eyeHeightOld;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void synota$keepSteadyEyeHeightDuringFirstPersonRoll(CallbackInfo ci) {
        if (!this.detached && this.entity instanceof Player player) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && player == mc.player && EpicFightNonCombatHelper.isPlayingDodgeAnimation(player)) {
                this.eyeHeightOld = this.eyeHeight;
                ci.cancel();
            }
        }
    }
}
