package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.ToadEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders Peach's Castle Lobby Toads with their authentic 1996 20-bone `toad.sm64skel` rig!
 */
public class ToadRenderer extends EntityRenderer<ToadEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/goomba.png");

    public ToadRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.4f;
    }

    @Override
    public void render(ToadEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        poseStack.scale(1.05f, 1.05f, 1.05f);

        // Anim 6 = classic Toad idle breathing/waving loop in Peach's Castle!
        float frame30 = (entity.tickCount + partialTick) * 1.15f;
        Sm64SkeletalActor.render(
                "toad", 6, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f
        );
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ToadEntity entity) {
        return FALLBACK;
    }
}
