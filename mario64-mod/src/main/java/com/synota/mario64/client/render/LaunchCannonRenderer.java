package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.LaunchCannonModel;
import com.synota.mario64.entity.LaunchCannonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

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
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getAimYaw()));
        poseStack.scale(-1.1f, -1.1f, 1.1f);
        poseStack.translate(0.0, -1.5, 0.0);

        model.setupAnim(entity, 0, 0, entity.tickCount + partialTick, 0, 0);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
        poseStack.popPose();

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(LaunchCannonEntity entity) {
        return TEXTURE;
    }
}
