package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.entity.WaterBombEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders Course 1's falling translucent water bombs (`water_bomb.sm64actor`) with a subtle wobble!
 */
public class WaterBombRenderer extends EntityRenderer<WaterBombEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/bob_omb.png");

    public WaterBombRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(WaterBombEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (!entity.isFalling()) {
            return;
        }
        float t = entity.tickCount + partialTick;
        float sx = 1.0f + 0.08f * Mth.sin(t * 0.45f);
        float sy = 1.0f - 0.08f * Mth.sin(t * 0.45f);

        poseStack.pushPose();
        poseStack.scale(sx, sy, sx);
        Sm64LevelMeshRenderer.renderActorMesh("water_bomb", poseStack, buffer, LightTexture.FULL_BRIGHT, 0.72f, 0.98f, 0.92f, 0.85f);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(WaterBombEntity entity) {
        return FALLBACK;
    }
}
