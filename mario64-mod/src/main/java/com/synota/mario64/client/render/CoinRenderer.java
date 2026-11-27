package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.CoinModel;
import com.synota.mario64.client.sm64.Sm64RomTextureLoader;
import com.synota.mario64.entity.CoinEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renders authentic 1996 SM64 4-frame spinning IA16 ROM Coin billboards (Yellow & Red Coins!)
 * extracted directly from baserom.us.z64 at runtime (falls back cleanly to CoinModel if no ROM).
 */
public class CoinRenderer extends EntityRenderer<CoinEntity> {
    private static final ResourceLocation TEX_YELLOW =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/yellow_coin.png");
    private static final ResourceLocation TEX_RED =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/red_coin.png");

    private final CoinModel fallbackModel;

    public CoinRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.fallbackModel = new CoinModel(ctx.bakeLayer(CoinModel.LAYER_LOCATION));
        this.shadowRadius = 0.25f;
    }

    @Override
    public void render(CoinEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        int frame = ((entity.tickCount / 2) + (entity.getId() & 3)) & 3;
        ResourceLocation romCoin = Sm64RomTextureLoader.getCoinFrameTexture(frame);

        if (romCoin != null) {
            boolean red = entity.isRedCoin();
            float half = red ? 0.36f : 0.30f;
            int r = 255;
            int g = red ? 24 : 238;
            int b = red ? 24 : 0;

            poseStack.pushPose();
            poseStack.translate(0.0, half + 0.08, 0.0);
            poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));

            VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(romCoin));
            Matrix4f pose = poseStack.last().pose();
            Matrix3f norm = poseStack.last().normal();

            vc.vertex(pose, -half, -half, 0.0f).color(r, g, b, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0, 0, 1).endVertex();
            vc.vertex(pose,  half, -half, 0.0f).color(r, g, b, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0, 0, 1).endVertex();
            vc.vertex(pose,  half,  half, 0.0f).color(r, g, b, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0, 0, 1).endVertex();
            vc.vertex(pose, -half,  half, 0.0f).color(r, g, b, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0, 0, 1).endVertex();
            poseStack.popPose();
        } else {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.36, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partialTick) * 6.5f));
            poseStack.scale(-0.75f, -0.75f, 0.75f);
            poseStack.translate(0.0, -0.75, 0.0);
            VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
            fallbackModel.renderToBuffer(poseStack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            poseStack.popPose();
        }

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(CoinEntity entity) {
        return entity.isRedCoin() ? TEX_RED : TEX_YELLOW;
    }
}
