package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.BobOmbBuddyEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders friendly Pink Bob-omb Buddies using compiled 13-bone `bobomb_buddy.sm64skel`!
 */
public class BobOmbBuddyRenderer extends EntityRenderer<BobOmbBuddyEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/bob_omb.png");

    public BobOmbBuddyRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.42f;
    }

    @Override
    public void render(BobOmbBuddyEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        poseStack.scale(1.15f, 1.15f, 1.15f);

        float frame30 = (entity.tickCount + partialTick) * 1.25f;
        Sm64SkeletalActor.render(
                "bobomb_buddy", 0, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f
        );
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(BobOmbBuddyEntity entity) {
        return FALLBACK;
    }
}
