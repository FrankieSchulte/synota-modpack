package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.KingBobOmbModel;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.KingBobOmbEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders King Bob-omb using our authentic 1996 SM64 30-bone skeletal animation rig (king_bobomb.sm64skel),
 * including billboard body & gloves, stomping walk (11), overhead struggle (7), and stunned flat (2)!
 */
public class KingBobOmbRenderer extends MobRenderer<KingBobOmbEntity, KingBobOmbModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/king_bob_omb.png");

    public KingBobOmbRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KingBobOmbModel(ctx.bakeLayer(KingBobOmbModel.LAYER_LOCATION)), 1.05f);
    }

    @Override
    public void render(KingBobOmbEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        poseStack.scale(0.95f, 0.95f, 0.95f);

        int animId = entity.getAnimId();
        float speed = (animId == 7) ? 2.2f : 1.5f;
        float frame30 = (entity.tickCount + partialTick) * speed;

        boolean drew = Sm64SkeletalActor.render(
                "king_bobomb", animId, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f
        );
        poseStack.popPose();
        if (!drew) {
            super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(KingBobOmbEntity entity) {
        return TEXTURE;
    }
}
