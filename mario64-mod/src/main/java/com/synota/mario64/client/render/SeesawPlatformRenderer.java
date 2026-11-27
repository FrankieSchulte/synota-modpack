package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.client.sm64.Sm64RomTextureLoader;
import com.synota.mario64.entity.SeesawPlatformEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Renders the exact 1996 SM64 Course 1 Tilting Seesaw Bridge (seesaw_platform.sm64actor). */
public class SeesawPlatformRenderer extends EntityRenderer<SeesawPlatformEntity> {
    public SeesawPlatformRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(SeesawPlatformEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float pitch = Mth.lerp(partialTick, entity.prevPitchDeg, entity.getPitchDeg());
        float yawDeg = entity.getPlatformYawDeg();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        Sm64LevelMeshRenderer.renderActorMesh("seesaw_platform", poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(SeesawPlatformEntity entity) {
        return Sm64RomTextureLoader.getWhiteTexture();
    }
}
