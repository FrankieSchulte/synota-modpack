package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.client.sm64.Sm64RomTextureLoader;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.BlueFishEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Renders schooling underwater Peach's Castle moat fish using the authentic 1996 3-bone blue_fish.sm64skel rig! */
public class BlueFishRenderer extends EntityRenderer<BlueFishEntity> {
    public BlueFishRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(BlueFishEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float yRot = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float xRot = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float frame30 = (entity.tickCount + partialTick) * 1.5f;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(xRot));
        poseStack.scale(0.85f, 0.85f, 0.85f);
        Sm64SkeletalActor.render(
                "blue_fish", 0, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f
        );
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(BlueFishEntity entity) {
        return Sm64RomTextureLoader.getWhiteTexture();
    }
}
