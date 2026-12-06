package com.synota.core.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Makes PlayerRevive's hold-left-click give-up timer immune to combat mods (such as Epic Fight)
 * that clear {@code mc.options.keyAttack.setDown(false)} each tick by checking the physical GLFW
 * mouse/key state for {@code keyAttack} when no GUI screen is open.
 */
@Pseudo
@Mixin(targets = "team.creative.playerrevive.client.ReviveEventClient", remap = false)
public abstract class PlayerReviveGiveUpInputMixin {

    @Redirect(
            method = "clientTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/KeyMapping;isDown()Z"
            ),
            require = 0
    )
    private boolean synota$checkPhysicalAttackHoldForGiveUp(KeyMapping keyMapping) {
        if (keyMapping.isDown()) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || keyMapping != mc.options.keyAttack || mc.screen != null || mc.getWindow() == null) {
            return false;
        }
        InputConstants.Key bound = keyMapping.getKey();
        if (bound == null || bound == InputConstants.UNKNOWN) {
            return false;
        }
        long window = mc.getWindow().getWindow();
        if (bound.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, bound.getValue()) == GLFW.GLFW_PRESS;
        }
        if (bound.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(window, bound.getValue());
        }
        return false;
    }
}
