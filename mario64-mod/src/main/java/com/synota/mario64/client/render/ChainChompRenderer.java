package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.ChainChompModel;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.client.sm64.Sm64SkeletalActor;
import com.synota.mario64.entity.ChainChompEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renders Chain Chomp using our authentic 1996 SM64 7-bone hinged-jaw skeletal animation rig
 * (chain_chomp.sm64skel) plus its heavy 3D metallic chain links curving smoothly from its stake!
 */
public class ChainChompRenderer extends MobRenderer<ChainChompEntity, ChainChompModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/chain_chomp.png");

    public ChainChompRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ChainChompModel(ctx.bakeLayer(ChainChompModel.LAYER_LOCATION)), 0.85f);
    }

    @Override
    protected void scale(ChainChompEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.35f, 1.35f, 1.35f);
    }

    @Override
    public void render(ChainChompEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        poseStack.translate(0.0, 1.18, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        poseStack.scale(0.92f, 0.92f, 0.92f);

        float frame30 = (entity.tickCount + partialTick) * 1.5f;
        boolean drewN64 = Sm64SkeletalActor.render(
                "chain_chomp", 0, frame30,
                poseStack, buffer, this.entityRenderDispatcher.cameraOrientation(),
                LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f
        );
        poseStack.popPose();

        if (!drewN64) {
            super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
        }

        // Always render the authentic 1996 3D ground-poundable wooden post (poundable_pole.sm64actor, scale 0.50)!
        renderWoodenPost(entity, partialTick, poseStack, buffer);

        if (!entity.isFreed()) {
            renderChainLinks(entity, partialTick, poseStack, buffer, packedLight);
        }
    }

    private void renderWoodenPost(ChainChompEntity entity, float partialTick, PoseStack poseStack, MultiBufferSource buffer) {
        double ex = Mth.lerp(partialTick, entity.xo, entity.getX());
        double ey = Mth.lerp(partialTick, entity.yo, entity.getY());
        double ez = Mth.lerp(partialTick, entity.zo, entity.getZ());
        Vec3 postPos = entity.getWoodenPostPos();

        poseStack.pushPose();
        poseStack.translate(postPos.x - ex, postPos.y - ey, postPos.z - ez);
        poseStack.scale(0.50f, 0.50f, 0.50f);
        Sm64LevelMeshRenderer.renderActorMesh("poundable_pole", poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f);
        poseStack.popPose();
    }

    private void renderChainLinks(ChainChompEntity entity, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        double ex = Mth.lerp(partialTick, entity.xo, entity.getX());
        double ey = Mth.lerp(partialTick, entity.yo, entity.getY()) + 0.65;
        double ez = Mth.lerp(partialTick, entity.zo, entity.getZ());

        Vec3 postPos = entity.getWoodenPostPos();
        double ax = postPos.x;
        double ay = postPos.y + 0.85;
        double az = postPos.z;

        Vec3 delta = new Vec3(ax - ex, ay - ey, az - ez);
        VertexConsumer vc = buffer.getBuffer(RenderType.entitySolid(TEXTURE));

        int links = 8;
        float linkSize = 0.21f;
        for (int i = 1; i < links; i++) {
            float t = i / (float) links;
            double slack = Math.max(0.0, 5.5 - delta.length());
            double sag = Math.sin(t * Math.PI) * (0.25 + slack * 0.16);
            double lx = delta.x * t;
            double ly = delta.y * t + 0.65 - sag;
            double lz = delta.z * t;

            poseStack.pushPose();
            poseStack.translate(lx, ly, lz);
            emitCube(vc, poseStack.last().pose(), poseStack.last().normal(), linkSize, packedLight);
            poseStack.popPose();
        }
    }

    private static void emitCube(VertexConsumer vc, Matrix4f mat, Matrix3f norm, float h, int light) {
        int r = 46, g = 50, b = 62, a = 255;
        emitFace(vc, mat, norm, -h, -h,  h,  h, -h,  h,  h,  h,  h, -h,  h,  h,  0,  0,  1, r, g, b, a, light);
        emitFace(vc, mat, norm,  h, -h, -h, -h, -h, -h, -h,  h, -h,  h,  h, -h,  0,  0, -1, r, g, b, a, light);
        emitFace(vc, mat, norm, -h, -h, -h, -h, -h,  h, -h,  h,  h, -h,  h, -h, -1,  0,  0, r, g, b, a, light);
        emitFace(vc, mat, norm,  h, -h,  h,  h, -h, -h,  h,  h, -h,  h,  h,  h,  1,  0,  0, r, g, b, a, light);
        emitFace(vc, mat, norm, -h,  h,  h,  h,  h,  h,  h,  h, -h, -h,  h, -h,  0,  1,  0, 72, 78, 94, a, light);
        emitFace(vc, mat, norm, -h, -h, -h,  h, -h, -h,  h, -h,  h, -h, -h,  h,  0, -1,  0, 28, 30, 38, a, light);
    }

    private static void emitFace(
            VertexConsumer vc, Matrix4f mat, Matrix3f norm,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            float nx, float ny, float nz, int r, int g, int b, int a, int light
    ) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).uv(0.05f, 0.05f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).uv(0.15f, 0.05f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).uv(0.15f, 0.15f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).uv(0.05f, 0.15f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(ChainChompEntity entity) {
        return TEXTURE;
    }
}
