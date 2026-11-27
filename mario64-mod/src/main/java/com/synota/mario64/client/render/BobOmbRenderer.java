package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.BobOmbModel;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.BobOmbEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders Bob-ombs with their authentic 1996 SM64 skeletal walking & spinning wind-up key rig (bobomb.sm64skel)!
 */
public class BobOmbRenderer extends MobRenderer<BobOmbEntity, BobOmbModel> {
    private static final ResourceLocation TEX_NORMAL =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/bob_omb.png");
    private static final ResourceLocation TEX_FLASH =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/bob_omb_flash.png");

    public BobOmbRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BobOmbModel(ctx.bakeLayer(BobOmbModel.LAYER_LOCATION)), 0.42f);
    }

    @Override
    public void render(BobOmbEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));

        float scale = 1.15f;
        float tintR = 1.0f, tintG = 1.0f, tintB = 1.0f;
        if (entity.isLit()) {
            scale *= 1.0f + 0.14f * Mth.sin((entity.tickCount + partialTick) * 1.15f);
            if ((entity.tickCount / 2) % 2 == 0) {
                tintR = 1.0f;
                tintG = 0.45f;
                tintB = 0.35f;
            }
        }
        poseStack.scale(scale, scale, scale);

        float speed = entity.isLit() ? 2.45f : 1.45f;
        float frame30 = (entity.tickCount + partialTick) * speed;

        boolean drew = Sm64SkeletalActor.render(
                "bobomb", 0, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, tintR, tintG, tintB, 1.0f
        );
        poseStack.popPose();
        if (!drew) {
            super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(BobOmbEntity entity) {
        if (entity.isLit() && (entity.tickCount / 3) % 2 == 0) {
            return TEX_FLASH;
        }
        return TEX_NORMAL;
    }
}
