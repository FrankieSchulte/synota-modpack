package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.entity.WoodenPostEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders Course 1's 5-coin spin-around wooden posts using compiled `poundable_pole.sm64actor`!
 */
public class WoodenPostRenderer extends EntityRenderer<WoodenPostEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/goomba.png");

    public WoodenPostRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.45f;
    }

    @Override
    public void render(WoodenPostEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (entity.getHits() >= 3) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0, -entity.getSinkOffset(), 0.0);
        Sm64LevelMeshRenderer.renderActorMesh("poundable_pole", poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(WoodenPostEntity entity) {
        return FALLBACK;
    }
}
