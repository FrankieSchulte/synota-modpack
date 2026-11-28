package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.block.PaintingPortalBlock;
import com.synota.mario64.block.PaintingPortalBlockEntity;
import com.synota.mario64.client.sm64.Sm64RomTextureLoader;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Custom zero-mixin BlockEntityRenderer for SM64 Liquid Painting Portals!
 * Subdivides the painting surface into a 16x16 vertex grid and applies:
 *  1. Continuous gentle ambient liquid sine-wave ripples (so it ALWAYS looks liquid & alive!)
 *  2. Real-time expanding 3D radial splash waves whenever a player nears or jumps through!
 * 100% compatible with Vanilla, Embeddium, and Oculus shaders.
 */
public class PaintingPortalRenderer implements BlockEntityRenderer<PaintingPortalBlockEntity> {
    private static final ResourceLocation TEX_BOBOMB =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/block/painting_bobomb_canvas.png");
    private static final ResourceLocation TEX_CASTLE =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/block/painting_castle_canvas.png");
    private static final ResourceLocation TEX_FRAME =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/block/painting_frame.png");

    private static final int GRID = 16;

    public PaintingPortalRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(
            PaintingPortalBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        Direction facing = be.getBlockState().getValue(PaintingPortalBlock.FACING);
        boolean isBobomb = be.isBobombCourse();
        // Expand Bob-omb painting canvas slightly into the gilded picture frame so zero seam sliver appears!
        float half = isBobomb ? (be.getCanvasHalfSize() + 0.085f) : be.getCanvasHalfSize();
        long nowMs = System.currentTimeMillis();
        float timeSec = (nowMs % 100000L) / 1000.0f;
        List<PaintingPortalBlockEntity.Ripple> ripples = be.getActiveRipples(nowMs);

        poseStack.pushPose();
        if (isBobomb && be.getLevel() != null && Sm64Dimension.isMushroomKingdom(be.getLevel())) {
            // Exact sub-block alignment with 1996 castle_inside bob_painting frame (-47.48, 86.51, 295.81)!
            poseStack.translate(0.54, 0.51, 0.81);
        } else {
            poseStack.translate(0.5, 0.5, 0.5);
        }

        // Rotate so local +Z points outward along the painting's FACING direction!
        float rotY = switch (facing) {
            case SOUTH -> 0.0f;
            case WEST -> -90.0f;
            case NORTH -> 180.0f;
            case EAST -> 90.0f;
            default -> 0.0f;
        };
        poseStack.mulPose(Axis.YP.rotationDegrees(rotY));

        // Draw gilded border frame for the Overworld placeable Castle Painting (Bob-omb already has a 7x7 gold block frame!)
        if (!isBobomb) {
            renderBorderFrame(poseStack, bufferSource, half);
        }

        // Precompute displaced 17x17 liquid mesh vertices
        float[][] zDisp = new float[GRID + 1][GRID + 1];
        float[][] uShift = new float[GRID + 1][GRID + 1];
        float[][] vShift = new float[GRID + 1][GRID + 1];

        float proxStr = be.getProximityStrength(partialTick);
        float proxU = be.getProximityU();
        float proxV = be.getProximityV();

        for (int iy = 0; iy <= GRID; iy++) {
            float v = iy / (float) GRID;
            for (int ix = 0; ix <= GRID; ix++) {
                float u = ix / (float) GRID;
                // Pin outer edges gently to the gilded picture frame so it stays framed while center ripples!
                float edgePin = Mth.sin(u * Mth.PI) * Mth.sin(v * Mth.PI);

                // 1. Subtle idle surface shimmer
                float wave = (float) (
                        Math.sin(u * 8.5 + timeSec * 2.2) * Math.cos(v * 7.5 - timeSec * 1.7) * 0.032
                                + Math.sin((u + v) * 10.0 - timeSec * 2.6) * 0.014
                );
                float du = (float) (Math.cos(v * 9.0 + timeSec * 2.1) * 0.003);
                float dv = (float) (Math.sin(u * 9.0 - timeSec * 1.9) * 0.003);

                // 2. Authentic 1996 SM64 multiplayer-safe proximity wobble (single closest player -> NEVER stacks!)
                if (proxStr > 0.005f) {
                    float pdx = u - proxU;
                    float pdy = v - proxV;
                    float pDist = Mth.sqrt(pdx * pdx + pdy * pdy);
                    float gauss = (float) Math.exp(-pDist * pDist * 6.5);
                    float proxWave = (float) Math.sin(pDist * 14.5 - timeSec * 6.2) * 0.16f + 0.09f;
                    float proxAmp = proxStr * gauss * proxWave;
                    wave += proxAmp;
                    if (pDist > 0.001f) {
                        float refract = proxAmp * 0.055f;
                        du += (pdx / pDist) * refract;
                        dv += (pdy / pDist) * refract;
                    }
                }

                // 3. Dive-in radial splash ripples (soft-clamped so simultaneous multiplayer dives NEVER explode!)
                float splashSum = 0.0f;
                float splashDu = 0.0f;
                float splashDv = 0.0f;
                for (PaintingPortalBlockEntity.Ripple r : ripples) {
                    float dt = (nowMs - r.startTimeMs) / 1000.0f;
                    if (dt < 0.0f || dt > 2.3f) {
                        continue;
                    }
                    float dx = u - r.u;
                    float dy = v - r.v;
                    float dist = Mth.sqrt(dx * dx + dy * dy);
                    float env = (float) (Math.exp(-dt * 1.95) * Math.exp(-dist * 3.3));
                    float ring = (float) Math.sin(dist * 25.0 - dt * 16.0);
                    float amp = r.strength * 0.30f * env * ring;
                    splashSum += amp;
                    if (dist > 0.001f) {
                        float refract = amp * 0.05f;
                        splashDu += (dx / dist) * refract;
                        splashDv += (dy / dist) * refract;
                    }
                }
                wave += Mth.clamp(splashSum, -0.42f, 0.42f);
                du += Mth.clamp(splashDu, -0.045f, 0.045f);
                dv += Mth.clamp(splashDv, -0.045f, 0.045f);

                zDisp[iy][ix] = Mth.clamp(wave, -0.52f, 0.52f) * edgePin;
                uShift[iy][ix] = du * edgePin;
                vShift[iy][ix] = dv * edgePin;
            }
        }

        ResourceLocation tex = TEX_CASTLE;
        String pKey = be.getPaintingKey();
        if (!pKey.isEmpty()) {
            ResourceLocation romTex = Sm64RomTextureLoader.getPaintingTexture(pKey);
            tex = (romTex != null) ? romTex : TEX_BOBOMB;
        }
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(tex));
        Matrix4f mat = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();

        int light = LightTexture.FULL_BRIGHT;

        for (int iy = 0; iy < GRID; iy++) {
            float v0 = iy / (float) GRID;
            float v1 = (iy + 1) / (float) GRID;
            float y0 = half - v0 * (half * 2.0f);
            float y1 = half - v1 * (half * 2.0f);

            for (int ix = 0; ix < GRID; ix++) {
                float u0 = ix / (float) GRID;
                float u1 = (ix + 1) / (float) GRID;
                float x0 = -half + u0 * (half * 2.0f);
                float x1 = -half + u1 * (half * 2.0f);

                float z00 = zDisp[iy][ix];
                float z10 = zDisp[iy][ix + 1];
                float z11 = zDisp[iy + 1][ix + 1];
                float z01 = zDisp[iy + 1][ix];

                // Glossy aqua-white liquid sheen modulates subtly with wave crest height!
                float crest = Mth.clamp((z00 + z10 + z11 + z01) * 0.25f * 2.6f, -0.15f, 0.25f);
                int rCol = Mth.clamp((int) ((0.96f + crest * 0.35f) * 255), 180, 255);
                int gCol = Mth.clamp((int) ((0.98f + crest * 0.45f) * 255), 195, 255);
                int bCol = 255;

                // Front face (+Z)
                emitVertex(vc, mat, norm, x0, y1, z01, u0 + uShift[iy + 1][ix], v1 + vShift[iy + 1][ix], rCol, gCol, bCol, 246, light, 0, 0, 1);
                emitVertex(vc, mat, norm, x1, y1, z11, u1 + uShift[iy + 1][ix + 1], v1 + vShift[iy + 1][ix + 1], rCol, gCol, bCol, 246, light, 0, 0, 1);
                emitVertex(vc, mat, norm, x1, y0, z10, u1 + uShift[iy][ix + 1], v0 + vShift[iy][ix + 1], rCol, gCol, bCol, 246, light, 0, 0, 1);
                emitVertex(vc, mat, norm, x0, y0, z00, u0 + uShift[iy][ix], v0 + vShift[iy][ix], rCol, gCol, bCol, 246, light, 0, 0, 1);

                // Back face (-Z) so looking from behind also shows shimmering liquid!
                emitVertex(vc, mat, norm, x0, y0, z00 - 0.02f, u0, v0, 180, 220, 255, 215, light, 0, 0, -1);
                emitVertex(vc, mat, norm, x1, y0, z10 - 0.02f, u1, v0, 180, 220, 255, 215, light, 0, 0, -1);
                emitVertex(vc, mat, norm, x1, y1, z11 - 0.02f, u1, v1, 180, 220, 255, 215, light, 0, 0, -1);
                emitVertex(vc, mat, norm, x0, y1, z01 - 0.02f, u0, v1, 180, 220, 255, 215, light, 0, 0, -1);
            }
        }

        poseStack.popPose();
    }

    private static void renderBorderFrame(PoseStack poseStack, MultiBufferSource bufferSource, float half) {
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEX_FRAME));
        Matrix4f mat = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();
        float outer = half + 0.16f;
        float z = 0.05f;
        int light = LightTexture.FULL_BRIGHT;

        // Top, Bottom, Left, Right gold frame bars
        emitQuad(vc, mat, norm, -outer, half, outer, outer, z, light);
        emitQuad(vc, mat, norm, -outer, -outer, outer, -half, z, light);
        emitQuad(vc, mat, norm, -outer, -half, -half, half, z, light);
        emitQuad(vc, mat, norm, half, -half, outer, half, z, light);
    }

    private static void emitQuad(VertexConsumer vc, Matrix4f mat, Matrix3f norm, float x0, float y0, float x1, float y1, float z, int light) {
        emitVertex(vc, mat, norm, x0, y0, z, 0, 1, 240, 200, 60, 255, light, 0, 0, 1);
        emitVertex(vc, mat, norm, x1, y0, z, 1, 1, 240, 200, 60, 255, light, 0, 0, 1);
        emitVertex(vc, mat, norm, x1, y1, z, 1, 0, 255, 224, 90, 255, light, 0, 0, 1);
        emitVertex(vc, mat, norm, x0, y1, z, 0, 0, 255, 224, 90, 255, light, 0, 0, 1);
    }

    private static void emitVertex(
            VertexConsumer vc, Matrix4f mat, Matrix3f norm,
            float x, float y, float z,
            float u, float v,
            int r, int g, int b, int a,
            int light, float nx, float ny, float nz
    ) {
        vc.vertex(mat, x, y, z)
                .color(r, g, b, a)
                .uv(Mth.clamp(u, 0.0f, 1.0f), Mth.clamp(v, 0.0f, 1.0f))
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(norm, nx, ny, nz)
                .endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(PaintingPortalBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
