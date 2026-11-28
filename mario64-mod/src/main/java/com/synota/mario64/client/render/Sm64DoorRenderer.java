package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.client.sm64.Sm64RomTextureLoader;
import com.synota.mario64.entity.Sm64DoorEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders every exact 1996 SM64 Castle Door & Star Door (castle_door, castle_door_0_star,
 * castle_door_1_star, castle_door_3_star, key_door, wooden_door, star_door) with smooth
 * hinge swinging or authentic Star Door sideways sliding!
 */
public class Sm64DoorRenderer extends EntityRenderer<Sm64DoorEntity> {
    public Sm64DoorRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(Sm64DoorEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float open = Mth.lerp(partialTick, entity.prevOpenProgress, entity.getOpenProgress());
        float baseYaw = entity.getBaseYawDeg();
        String model = entity.getDoorModel();

        poseStack.pushPose();
        if (entity.isStarSlidingDoor()) {
            // Exact star_door.inc.c sideways slide (-128 SM64 units = -1.16 blocks along local -X)
            poseStack.mulPose(Axis.YP.rotationDegrees(baseYaw));
            poseStack.translate(-open * 1.16, 0.0, 0.0);
        } else {
            // Entity origin is the exact 1996 leaf center; hinge sits at local X = -0.71 (outer doorframe jamb!)
            // Slightly scale width 1.035x to seal the 1-pixel doorframe seam cleanly on 90-deg interior doorways!
            float swingDeg = entity.getSwingSign() * open * 92.0f;
            poseStack.mulPose(Axis.YP.rotationDegrees(baseYaw));
            poseStack.translate(-0.715, 0.0, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(swingDeg));
            poseStack.scale(1.035f, 1.015f, 1.0f);
        }
        Sm64LevelMeshRenderer.renderActorMesh(model, poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(Sm64DoorEntity entity) {
        return Sm64RomTextureLoader.getWhiteTexture();
    }
}
