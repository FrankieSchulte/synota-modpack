package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.ClientSm64State;
import com.synota.mario64.client.model.PowerStarModel;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.entity.PowerStarEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders the spinning golden 3D SM64 Power Star using the authentic 1996 N64 star actor mesh
 * (falling back cleanly to PowerStarModel if unavailable).
 * Renders as a translucent ghost-blue Star for players who already collected it!
 */
public class PowerStarRenderer extends EntityRenderer<PowerStarEntity> {
    private static final ResourceLocation TEX_GOLD =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/power_star.png");
    private static final ResourceLocation TEX_COLLECTED =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/power_star_collected.png");

    private final PowerStarModel model;

    public PowerStarRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new PowerStarModel(ctx.bakeLayer(PowerStarModel.LAYER_LOCATION));
        this.shadowRadius = 0.45f;
    }

    @Override
    public void render(PowerStarEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        boolean collected = ClientSm64State.hasCollectedStar(entity.getStarId());
        float age = entity.tickCount + partialTick;
        float bob = Mth.sin(age * 0.12f) * 0.14f;

        poseStack.pushPose();
        poseStack.translate(0.0, 0.78 + bob, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 3.8f));

        float tintR = collected ? 0.42f : 1.0f;
        float tintG = collected ? 0.68f : 0.96f;
        float tintB = collected ? 1.0f : 0.35f;
        float alpha = collected ? 0.52f : 1.0f;

        // Render authentic 1996 3D N64 Power Star mesh!
        boolean drewN64 = Sm64LevelMeshRenderer.renderActorMesh(
                "star", poseStack, buffer, LightTexture.FULL_BRIGHT, tintR, tintG, tintB, alpha
        );
        if (!drewN64) {
            poseStack.scale(-1.05f, -1.05f, 1.05f);
            poseStack.translate(0.0, -0.75, 0.0);
            ResourceLocation tex = getTextureLocation(entity);
            RenderType rt = collected ? RenderType.entityTranslucent(tex) : RenderType.entityCutoutNoCull(tex);
            VertexConsumer vc = buffer.getBuffer(rt);
            model.renderToBuffer(poseStack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, alpha);
        }
        poseStack.popPose();

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(PowerStarEntity entity) {
        return ClientSm64State.hasCollectedStar(entity.getStarId()) ? TEX_COLLECTED : TEX_GOLD;
    }
}
