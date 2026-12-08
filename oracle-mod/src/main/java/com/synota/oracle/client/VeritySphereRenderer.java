package com.synota.oracle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.oracle.SynotaOracle;
import com.synota.oracle.entity.VerityEntity;
import net.minecraft.Util;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * 100% original, zero-mixin, Iris, Sodium, Voxy &amp; Bliss shader-safe 3D sphere renderer for {@link VerityEntity}.
 *
 * <p>Renders an unshaded ~55cm (radius 0.275 blocks) bright-yellow UV sphere with crisp minimalist
 * front-hemisphere facial expressions ({@code happy}, {@code neutral}, {@code serious}, {@code curious},
 * {@code annoyed} + open-mouth talking variants), fullbright lighting ({@link LightTexture#FULL_BRIGHT}),
 * gentle floating bob, and real-time 50 Hz RMS speech squash-and-stretch.
 */
public final class VeritySphereRenderer extends EntityRenderer<VerityEntity> {
    private static final float SPHERE_RADIUS = 0.285f; // ~57cm smooth classic floating sphere
    private static final int LAT_SEGS = 28;
    private static final int LON_SEGS = 44;

    private static final ResourceLocation TEX_HAPPY = tex("happy");
    private static final ResourceLocation TEX_HAPPY_TALKING = tex("happy_talking");
    private static final ResourceLocation TEX_NEUTRAL = tex("neutral");
    private static final ResourceLocation TEX_NEUTRAL_TALKING = tex("neutral_talking");
    private static final ResourceLocation TEX_SERIOUS = tex("serious");
    private static final ResourceLocation TEX_SERIOUS_TALKING = tex("serious_talking");
    private static final ResourceLocation TEX_CURIOUS = tex("curious");
    private static final ResourceLocation TEX_ANNOYED = tex("annoyed");

    private record SphereQuad(
            float x0, float y0, float z0, float u0, float v0, int r0, int g0, int b0,
            float x1, float y1, float z1, float u1, float v1, int r1, int g1, int b1,
            float x2, float y2, float z2, float u2, float v2, int r2, int g2, int b2,
            float x3, float y3, float z3, float u3, float v3, int r3, int g3, int b3
    ) {}

    private static final SphereQuad[] SPHERE_QUADS = buildSphereMesh();

    public VeritySphereRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.25f;
        this.shadowStrength = 0.42f;
    }

    @Override
    public ResourceLocation getTextureLocation(VerityEntity entity) {
        return selectTexture(entity, Util.getMillis());
    }

    @Override
    public void render(
            VerityEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        long nowMs = Util.getMillis();
        float amp = VerityClientState.getSpeechAmplitudeForEntity(entity, nowMs);
        ResourceLocation texture = selectTexture(entity, nowMs, amp);

        float ageTicks = entity.tickCount + partialTick;
        float bobY = Mth.sin(ageTicks * 0.11f) * 0.045f + amp * 0.025f;
        float yaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot()) * 0.65f;

        // Volume-preserving squash-and-stretch driven live by 50 Hz speech RMS
        float scaleY = 1.0f + amp * 0.16f;
        float scaleXZ = 1.0f - amp * 0.07f;

        poseStack.pushPose();
        poseStack.translate(0.0, SPHERE_RADIUS + 0.03 + bobY, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.scale(scaleXZ, scaleY, scaleXZ);

        // Standard entityCutoutNoCull + FULL_BRIGHT + uniform top normal + baked smooth studio-sphere vertex
        // shading -> vibrant smooth 3D yellow sphere matching reference artwork across vanilla & Iris/Photon/Solas shaders
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f poseMat = pose.pose();

        for (SphereQuad q : SPHERE_QUADS) {
            emitVertex(vc, pose, poseMat, q.x0, q.y0, q.z0, q.u0, q.v0, q.r0, q.g0, q.b0);
            emitVertex(vc, pose, poseMat, q.x1, q.y1, q.z1, q.u1, q.v1, q.r1, q.g1, q.b1);
            emitVertex(vc, pose, poseMat, q.x2, q.y2, q.z2, q.u2, q.v2, q.r2, q.g2, q.b2);
            emitVertex(vc, pose, poseMat, q.x3, q.y3, q.z3, q.u3, q.v3, q.r3, q.g3, q.b3);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void emitVertex(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Matrix4f poseMat,
            float x,
            float y,
            float z,
            float u,
            float v,
            int r,
            int g,
            int b
    ) {
        vc.addVertex(poseMat, x, y, z)
                .setColor(r, g, b, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
    }

    private static ResourceLocation selectTexture(VerityEntity entity, long nowMs) {
        return selectTexture(entity, nowMs, VerityClientState.getSpeechAmplitudeForEntity(entity, nowMs));
    }

    private static ResourceLocation selectTexture(VerityEntity entity, long nowMs, float amp) {
        if (entity.getAnnoyedTicks() > 0) {
            return TEX_ANNOYED;
        }
        if (VerityClientState.isThinkingForEntity(entity, nowMs)) {
            return TEX_CURIOUS;
        }
        String expr = VerityClientState.resolveExpressionForEntity(entity);
        boolean mouthOpen = amp > 0.14f;
        return switch (expr) {
            case "happy" -> mouthOpen ? TEX_HAPPY_TALKING : TEX_HAPPY;
            case "serious" -> mouthOpen ? TEX_SERIOUS_TALKING : TEX_SERIOUS;
            case "curious" -> TEX_CURIOUS;
            case "annoyed" -> TEX_ANNOYED;
            default -> mouthOpen ? TEX_NEUTRAL_TALKING : TEX_NEUTRAL;
        };
    }

    private static SphereQuad[] buildSphereMesh() {
        SphereQuad[] quads = new SphereQuad[LAT_SEGS * LON_SEGS];
        int idx = 0;

        for (int lat = 0; lat < LAT_SEGS; lat++) {
            double phi0 = -Math.PI * 0.5 + (Math.PI * lat) / LAT_SEGS;
            double phi1 = -Math.PI * 0.5 + (Math.PI * (lat + 1)) / LAT_SEGS;
            float y0 = (float) Math.sin(phi0);
            float r0 = (float) Math.cos(phi0);
            float y1 = (float) Math.sin(phi1);
            float r1 = (float) Math.cos(phi1);

            for (int lon = 0; lon < LON_SEGS; lon++) {
                double th0 = (2.0 * Math.PI * lon) / LON_SEGS;
                double th1 = (2.0 * Math.PI * (lon + 1)) / LON_SEGS;

                float nx00 = r0 * (float) Math.sin(th0);
                float nz00 = r0 * (float) Math.cos(th0);
                float nx10 = r0 * (float) Math.sin(th1);
                float nz10 = r0 * (float) Math.cos(th1);
                float nx11 = r1 * (float) Math.sin(th1);
                float nz11 = r1 * (float) Math.cos(th1);
                float nx01 = r1 * (float) Math.sin(th0);
                float nz01 = r1 * (float) Math.cos(th0);

                // Only project the crisp 256x256 face onto quads touching the front hemisphere (+Z).
                // Back-hemisphere quads sample pure solid yellow (0.02, 0.02) so there is zero wrap seam!
                float maxNz = Math.max(Math.max(nz00, nz10), Math.max(nz11, nz01));
                float u00, v00, u10, v10, u11, v11, u01, v01;
                if (maxNz > 0.08f) {
                    float[] uv00 = projectFrontUv(nx00, y0, nz00);
                    float[] uv10 = projectFrontUv(nx10, y0, nz10);
                    float[] uv11 = projectFrontUv(nx11, y1, nz11);
                    float[] uv01 = projectFrontUv(nx01, y1, nz01);
                    u00 = uv00[0]; v00 = uv00[1];
                    u10 = uv10[0]; v10 = uv10[1];
                    u11 = uv11[0]; v11 = uv11[1];
                    u01 = uv01[0]; v01 = uv01[1];
                } else {
                    u00 = u10 = u11 = u01 = 0.02f;
                    v00 = v10 = v11 = v01 = 0.02f;
                }

                int[] c00 = shadeSphereVertex(nx00, y0, nz00);
                int[] c10 = shadeSphereVertex(nx10, y0, nz10);
                int[] c11 = shadeSphereVertex(nx11, y1, nz11);
                int[] c01 = shadeSphereVertex(nx01, y1, nz01);

                quads[idx++] = new SphereQuad(
                        nx00 * SPHERE_RADIUS, y0 * SPHERE_RADIUS, nz00 * SPHERE_RADIUS, u00, v00, c00[0], c00[1], c00[2],
                        nx10 * SPHERE_RADIUS, y0 * SPHERE_RADIUS, nz10 * SPHERE_RADIUS, u10, v10, c10[0], c10[1], c10[2],
                        nx11 * SPHERE_RADIUS, y1 * SPHERE_RADIUS, nz11 * SPHERE_RADIUS, u11, v11, c11[0], c11[1], c11[2],
                        nx01 * SPHERE_RADIUS, y1 * SPHERE_RADIUS, nz01 * SPHERE_RADIUS, u01, v01, c01[0], c01[1], c01[2]
                );
            }
        }
        return quads;
    }

    /**
     * Soft baked studio-sphere shading so Verity reads as a smooth, glowing 3D yellow ball
     * (bright luminous top/front crown, gentle warm golden shading on the lower underside)
     * without turning murky under Photon/Solas shaders or dark caves.
     */
    private static int[] shadeSphereVertex(float nx, float ny, float nz) {
        // Soft overhead + slightly front-biased key light
        float ndotl = nx * 0.14f + ny * 0.78f + nz * 0.61f;
        float wrap = Mth.clamp((ndotl + 0.55f) / 1.55f, 0.0f, 1.0f);
        // Subtle warm shading range: top/front = pure 255/255/255, underside = warm 224/204/175
        int r = Math.round(Mth.lerp((float) Math.pow(wrap, 0.85), 224.0f, 255.0f));
        int g = Math.round(Mth.lerp((float) Math.pow(wrap, 0.92), 204.0f, 255.0f));
        int b = Math.round(Mth.lerp((float) Math.pow(wrap, 1.05), 178.0f, 255.0f));
        return new int[]{r, g, b};
    }

    /**
     * Clean undistorted front-hemisphere projection matching our 256x256 face textures (scale=1.24).
     * Projects straight-on orthographically blended with gentle curvature so the tall oval eyes
     * and wide dimpled smile never pinch at the cheeks.
     */
    private static float[] projectFrontUv(float nx, float ny, float nz) {
        // Gentle spherical compression matches 2D orb proportion when viewed from the front
        float zSafe = Math.max(0.0f, nz);
        float blend = 0.86f + 0.14f * zSafe;
        float fx = (nx / blend) / 1.24f;
        float fy = (-ny / blend) / 1.24f;
        float u = Mth.clamp(0.5f + fx * 0.5f, 0.02f, 0.98f);
        float v = Mth.clamp(0.5f + fy * 0.5f, 0.02f, 0.98f);
        return new float[]{u, v};
    }

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(SynotaOracle.MOD_ID, "textures/entity/verity/" + name + ".png");
    }
}
