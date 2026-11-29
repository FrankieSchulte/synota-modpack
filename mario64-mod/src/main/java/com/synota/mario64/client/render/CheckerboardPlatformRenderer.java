package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.client.sm64.Sm64RomTextureLoader;
import com.synota.mario64.entity.CheckerboardPlatformEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Renders the exact 1996 SM64 Course 1 Checkerboard Elevator (checkerboard_platform.sm64actor) at scale (0.7, 1.5, 0.7). */
public class CheckerboardPlatformRenderer extends EntityRenderer<CheckerboardPlatformEntity> {
    public CheckerboardPlatformRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(CheckerboardPlatformEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Vec3 worldPos = entity.computeWorldPos(partialTick);
        float pitch = entity.computePitchDeg(partialTick);
        poseStack.pushPose();
        poseStack.translate(worldPos.x - entity.getX(), worldPos.y - entity.getY(), worldPos.z - entity.getZ());
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.scale(0.7f, 1.5f, 0.7f);
        Sm64LevelMeshRenderer.renderActorMesh("checkerboard_platform", poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(CheckerboardPlatformEntity entity) {
        return Sm64RomTextureLoader.getWhiteTexture();
    }
}
