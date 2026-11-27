package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.KoopaQuickEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders Koopa the Quick using our authentic 1996 SM64 15-bone skeletal animation rig (koopa.sm64skel)!
 */
public class KoopaQuickRenderer extends EntityRenderer<KoopaQuickEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/block/sm64_transparent.png");

    public KoopaQuickRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.85f;
    }

    @Override
    public void render(KoopaQuickEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        // Koopa the Quick is scaled ~2.35x larger than standard Koopas in 1996 SM64!
        poseStack.scale(2.35f, 2.35f, 2.35f);

        int animId = entity.getAnimId();
        float speed = (entity.getRaceState() == KoopaQuickEntity.STATE_RACING) ? 2.15f : 1.5f;
        float frame30 = (entity.tickCount + partialTick) * speed;

        Sm64SkeletalActor.render(
                "koopa", animId, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f
        );
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(KoopaQuickEntity entity) {
        return FALLBACK;
    }
}
