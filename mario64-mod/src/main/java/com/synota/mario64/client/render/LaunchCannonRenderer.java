package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.LaunchCannonModel;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.entity.LaunchCannonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the SM64 Launch Cannon using the authentic 1996 3D N64 cannon_base & cannon_barrel meshes
 * (swiveling smoothly with rider aim yaw & pitch, with clean fallback to LaunchCannonModel!).
 */
public class LaunchCannonRenderer extends EntityRenderer<LaunchCannonEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/launch_cannon.png");

    private final LaunchCannonModel model;

    public LaunchCannonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new LaunchCannonModel(ctx.bakeLayer(LaunchCannonModel.LAYER_LOCATION));
        this.shadowRadius = 0.65f;
    }

    @Override
    public void render(LaunchCannonEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (!entity.isOpen()) {
            // Authentic 1996 SM64 sealed Cannon Hatch Lid until Bob-omb Buddy opens the cannons!
            poseStack.pushPose();
            poseStack.translate(0.0, 0.22, 0.0);
            Sm64LevelMeshRenderer.renderActorMesh("cannon_lid", poseStack, buffer, packedLight, 1.0f, 1.0f, 1.0f, 1.0f);
            poseStack.popPose();
            super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.0, 0.72, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getAimYaw()));
        poseStack.scale(0.76f, 0.76f, 0.76f);

        boolean drewBase = Sm64LevelMeshRenderer.renderActorMesh(
                "cannon_base", poseStack, buffer, packedLight, 1.0f, 1.0f, 1.0f, 1.0f
        );
        poseStack.pushPose();
        poseStack.translate(0.0, 0.25, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0f + entity.getAimPitch()));
        boolean drewBarrel = Sm64LevelMeshRenderer.renderActorMesh(
                "cannon_barrel", poseStack, buffer, packedLight, 1.0f, 1.0f, 1.0f, 1.0f
        );
        poseStack.popPose();
        poseStack.popPose();

        if (!drewBase || !drewBarrel) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getAimYaw()));
            poseStack.scale(-1.1f, -1.1f, 1.1f);
            poseStack.translate(0.0, -1.5, 0.0);
            model.setupAnim(entity, 0, 0, entity.tickCount + partialTick, 0, 0);
            VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
            poseStack.popPose();
        }

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(LaunchCannonEntity entity) {
        return TEXTURE;
    }
}
