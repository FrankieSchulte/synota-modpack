package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.entity.SkyCoinRingEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders Course 1's iconic 5 Floating Sky Coin Rings (8 outer spinning yellow coins + glowing center red trigger coin)!
 */
public class SkyCoinRingRenderer extends EntityRenderer<SkyCoinRingEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/yellow_coin.png");

    public SkyCoinRingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(SkyCoinRingEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (entity.isCollected()) {
            return;
        }
        float spinDeg = (entity.tickCount + partialTick) * 14.0f;
        double radius = 1.95;

        // 8 outer golden coins forming a vertical ring perpendicular to the East->West sky flight path!
        for (int i = 0; i < 8; i++) {
            double ang = (Math.PI * 2.0 * i) / 8.0;
            double cy = Math.sin(ang) * radius;
            double cz = Math.cos(ang) * radius;
            poseStack.pushPose();
            poseStack.translate(0.0, cy, cz);
            poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg + i * 25.0f));
            poseStack.scale(0.95f, 0.95f, 0.95f);
            Sm64LevelMeshRenderer.renderActorMesh(
                    "yellow_coin", poseStack, buffer,
                    LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f
            );
            poseStack.popPose();
        }

        // Center trigger coin (vibrant red-gold spinning target right in the center of the ring!)
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-spinDeg * 1.25f));
        poseStack.scale(1.22f, 1.22f, 1.22f);
        Sm64LevelMeshRenderer.renderActorMesh(
                "red_coin", poseStack, buffer,
                LightTexture.FULL_BRIGHT, 1.0f, 0.92f, 0.85f, 1.0f
        );
        poseStack.popPose();

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SkyCoinRingEntity entity) {
        return FALLBACK;
    }
}
