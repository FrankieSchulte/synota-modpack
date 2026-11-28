package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.entity.BowlingBallEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders Course 1's iconic 1996 Rolling Iron Bowling Balls using compiled `bowling_ball.sm64actor`
 * (2.6x camera-billboarded dark glossy sphere directly from bobomb_seg8_dl_08022D08)!
 */
public class BowlingBallRenderer extends EntityRenderer<BowlingBallEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/bob_omb.png");

    public BowlingBallRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.85f;
    }

    @Override
    public void render(BowlingBallEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        // Exact 1996 SM64 GEO_BILLBOARD spherical iron boulder facing camera cleanly!
        poseStack.translate(0.0, 0.25, 0.0);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        Sm64LevelMeshRenderer.renderActorMesh(
                "bowling_ball", poseStack, buffer,
                LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f
        );
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(BowlingBallEntity entity) {
        return FALLBACK;
    }
}
