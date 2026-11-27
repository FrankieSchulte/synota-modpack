package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.GoombaModel;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.GoombaEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders Goombas with their authentic 1996 SM64 skeletal waddle animation & billboard body sphere (goomba.sm64skel)!
 */
public class GoombaRenderer extends MobRenderer<GoombaEntity, GoombaModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/goomba.png");

    public GoombaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GoombaModel(ctx.bakeLayer(GoombaModel.LAYER_LOCATION)), 0.42f);
    }

    @Override
    public void render(GoombaEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        if (entity.isSquashed()) {
            poseStack.scale(1.85f, 0.26f, 1.85f);
        } else {
            poseStack.scale(1.45f, 1.45f, 1.45f);
        }
        float speed = entity.getDeltaMovement().horizontalDistance() > 0.03 ? 2.0f : 1.15f;
        float frame30 = (entity.tickCount + partialTick) * speed;

        boolean drew = Sm64SkeletalActor.render(
                "goomba", 0, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f
        );
        poseStack.popPose();
        if (!drew) {
            super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(GoombaEntity entity) {
        return TEXTURE;
    }
}
