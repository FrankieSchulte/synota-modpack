package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.CoinModel;
import com.synota.mario64.entity.CoinEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CoinRenderer extends EntityRenderer<CoinEntity> {
    private static final ResourceLocation TEX_YELLOW =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/yellow_coin.png");
    private static final ResourceLocation TEX_RED =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/red_coin.png");

    private final CoinModel model;

    public CoinRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.model = new CoinModel(ctx.bakeLayer(CoinModel.LAYER_LOCATION));
        this.shadowRadius = 0.25f;
    }

    @Override
    public void render(CoinEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;
        float bob = Mth.sin(age * 0.14f) * 0.08f;
        float scale = entity.isRedCoin() ? 0.92f : 0.78f;

        poseStack.pushPose();
        poseStack.translate(0.0, 0.48 + bob, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 6.5f));
        poseStack.scale(-scale, -scale, scale);
        poseStack.translate(0.0, -1.0, 0.0);

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        model.renderToBuffer(poseStack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
        poseStack.popPose();

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(CoinEntity entity) {
        return entity.isRedCoin() ? TEX_RED : TEX_YELLOW;
    }
}
