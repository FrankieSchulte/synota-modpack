package com.synota.core.mixin;

import com.synota.core.client.graphics.PhotonShaderState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * Fixes solid pitch-black entity/player nametag rectangles when Photon Shaders v1.4 is active on
 * Minecraft 1.21.1.
 *
 * <p>Photon's {@code shaders.properties} disables {@code gbuffers_entities_translucent} on
 * {@code MC_VERSION <= 12111}, so Iris routes {@code ShaderKey.TEXT} into opaque
 * {@code gbuffers_entities} ({@code blend = off}). In vanilla {@link EntityRenderer#renderNameTag},
 * Pass 1 draws a translucent black background quad ({@code 0x40000000}, {@code depthWrite = false})
 * into {@code RenderType.textSeeThrough} which flushes without alpha blending and paints solid
 * {@code (0,0,0)} over the entire nametag whenever any solid terrain/object exists behind it
 * ({@code depthtex0 < 1.0}).
 *
 * <p>When Photon is active, this mixin zeroes the nametag background box ({@code arg 8 = 0}) and
 * enables a crisp 1px drop shadow ({@code arg 4 = true}) on the depth-writing
 * {@link Font.DisplayMode#NORMAL} pass so player and mob nametags stay clean and readable over
 * snow, sky, and solid terrain alike without affecting chat, GUIs, or other shader packs.
 */
@Mixin(EntityRenderer.class)
public abstract class PhotonNametagFixMixin {

    @ModifyArgs(
            method = "renderNameTag(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Font;drawInBatch(Lnet/minecraft/network/chat/Component;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)I"
            )
    )
    private void synota$fixPhotonOpaqueNametagBox(Args args) {
        if (!PhotonShaderState.isPhotonActive()) {
            return;
        }
        // Remove the black background quad that renders opaque black in gbuffers_entities
        args.set(8, 0);

        // Add crisp 1px drop shadow on the depth-writing NORMAL pass for legibility over bright backgrounds
        Font.DisplayMode mode = args.get(7);
        if (mode == Font.DisplayMode.NORMAL) {
            args.set(4, Boolean.TRUE);
        }
    }
}
