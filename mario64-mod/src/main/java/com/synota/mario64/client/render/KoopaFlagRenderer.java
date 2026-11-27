package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.KoopaFlagEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the authentic 1996 SM64 skeletal-animated Koopa Race Finish Flag atop Bob-omb Summit!
 */
public class KoopaFlagRenderer extends EntityRenderer<KoopaFlagEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/block/sm64_transparent.png");

    public KoopaFlagRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.25f;
    }

    @Override
    public void render(KoopaFlagEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float frame30 = (entity.tickCount + partialTick) * 1.5f;
        Sm64SkeletalActor.render(
                "koopa_flag", 0, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f
        );
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(KoopaFlagEntity entity) {
        return FALLBACK;
    }
}
