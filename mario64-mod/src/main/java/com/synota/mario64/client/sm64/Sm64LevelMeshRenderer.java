package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Zero-mixin 1:1 1996 Super Mario 64 level, skybox, billboard-tree, signpost & actor 3D renderer!
 *  - Renders the authentic 1996 SM64 water_skybox panorama in AFTER_SKY (never night/sunset!)
 *  - Renders smooth-sloped 1:1 N64 level meshes in AFTER_SOLID_BLOCKS & AFTER_TRANSLUCENT_BLOCKS
 *  - Renders every bubbly tree as a true camera-facing 1996 SM64 billboard (GEO_BILLBOARD!)
 *  - Renders all 1996 wooden signposts & 3D warp pipes cleanly!
 * 100% compatible with Vanilla, Embeddium, and Oculus shaders!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Sm64LevelMeshRenderer {
    private Sm64LevelMeshRenderer() {}

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }

        RenderLevelStageEvent.Stage stage = event.getStage();
        Vec3 camPos = event.getCamera().getPosition();
        Sm64Dimension.Zone zone = Sm64Dimension.detectZone(camPos.z);

        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            renderSm64Skybox(event.getPoseStack(), mc.renderBuffers().bufferSource(), zone);
            return;
        }

        boolean solidPass = stage == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS;
        boolean translucentPass = stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS;
        if (!solidPass && !translucentPass) {
            return;
        }

        Sm64BinaryMesh mesh = Sm64BinaryMesh.getLevelMesh(zone.meshId);
        if (mesh == null) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        float scrollU = 0.0f;
        float scrollV = 0.0f;
        if (translucentPass && zone == Sm64Dimension.Zone.COURTYARD) {
            float t = ((System.currentTimeMillis() % 100000L) / 1000.0f);
            scrollU = (t * 0.06f) % 1.0f;
            scrollV = (t * 0.12f) % 1.0f;
        }

        poseStack.pushPose();
        poseStack.translate(zone.origin.x - camPos.x, zone.origin.y - camPos.y, zone.origin.z - camPos.z);

        // Pass 1: Non-decal geometry (solid/cutout in solidPass, water/glass in translucentPass)
        renderMeshBatches(mesh, poseStack, bufferSource, translucentPass, false, LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f, scrollU, scrollV, false);
        bufferSource.endBatch();

        // Pass 2: True N64 ZMODE_DEC hardware polygon-offset decals (bridge shadows, carpets, sun compass, tree shadows)
        RenderSystem.polygonOffset(-3.0f, -3.0f);
        RenderSystem.enablePolygonOffset();
        renderMeshBatches(mesh, poseStack, bufferSource, translucentPass, true, LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f, 0.0f, 0.0f, false);
        bufferSource.endBatch();
        RenderSystem.disablePolygonOffset();
        RenderSystem.polygonOffset(0.0f, 0.0f);

        if (solidPass) {
            renderZoneDynamicObjects(zone, camPos, poseStack, bufferSource);
            bufferSource.endBatch();
        }

        poseStack.popPose();
    }

    /**
     * Renders the iconic 1996 SM64 sunny blue cloud & mountain skybox cylinder + zenith/nadir caps
     * centered on the camera so Mushroom Kingdom ALWAYS has authentic SM64 daylight sky!
     * Inside Peach's Castle Lobby, renders a solid dark castle-interior stone backdrop (#1A1E28)
     * so bright sky NEVER peeks through any micro-seam around frames or doorways!
     */
    private static void renderSm64Skybox(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Sm64Dimension.Zone zone) {
        boolean isIndoor = (zone == Sm64Dimension.Zone.LOBBY);
        ResourceLocation skyTex = isIndoor
                ? Sm64RomTextureLoader.getWhiteTexture()
                : Sm64RomTextureLoader.getWaterSkyboxTexture();
        if (skyTex == null) {
            skyTex = Sm64RomTextureLoader.getWhiteTexture();
        }
        int skyR = isIndoor ? 26 : 255;
        int skyG = isIndoor ? 30 : 255;
        int skyB = isIndoor ? 40 : 255;

        RenderSystem.depthMask(false);
        poseStack.pushPose();
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(skyTex));
        Matrix4f pose = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();

        final int slices = 24;
        final float radius = 190.0f;
        final float yBot = -95.0f;
        final float yTop = 145.0f;
        // SM64 skybox repeats 2 full panoramic wraps around 360 degrees (matching real SM64 8-tile skybox FOV)
        final float uRepeats = 2.0f;

        for (int i = 0; i < slices; i++) {
            float a0 = (float) (2.0 * Math.PI * i / slices);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / slices);
            float x0 = Mth.cos(a0) * radius;
            float z0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius;
            float z1 = Mth.sin(a1) * radius;
            float u0 = (i / (float) slices) * uRepeats;
            float u1 = ((i + 1) / (float) slices) * uRepeats;

            // Inner wall facing camera
            emitSkyVert(vc, pose, norm, x0, yBot, z0, u0, 0.99f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x1, yBot, z1, u1, 0.99f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x1, yTop, z1, u1, 0.01f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x0, yTop, z0, u0, 0.01f, skyR, skyG, skyB);

            // Zenith sky cap (samples bright top-row zenith sky blue)
            emitSkyVert(vc, pose, norm, x0, yTop, z0, u0, 0.01f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x1, yTop, z1, u1, 0.01f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, 0.0f, yTop + 45.0f, 0.0f, u0, 0.01f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, 0.0f, yTop + 45.0f, 0.0f, u0, 0.01f, skyR, skyG, skyB);

            // Nadir cap (samples horizon haze below void)
            emitSkyVert(vc, pose, norm, 0.0f, yBot - 35.0f, 0.0f, u0, 0.99f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, 0.0f, yBot - 35.0f, 0.0f, u0, 0.99f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x1, yBot, z1, u1, 0.99f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x0, yBot, z0, u0, 0.99f, skyR, skyG, skyB);
        }

        bufferSource.endBatch();
        poseStack.popPose();
        RenderSystem.depthMask(true);
    }

    private static void emitSkyVert(VertexConsumer vc, Matrix4f pose, Matrix3f norm,
                                    float x, float y, float z, float u, float v, int r, int g, int b) {
        vc.vertex(pose, x, y, z)
                .color(r, g, b, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0f, 1.0f, 0.0f)
                .endVertex();
    }

    /**
     * Renders true 1996 SM64 camera-facing billboard bubbly trees (GEO_BILLBOARD!) and all exact
     * 1996 wooden signposts & 3D arrival warp pipes in the active zone!
     */
    private static void renderZoneDynamicObjects(
            Sm64Dimension.Zone zone,
            Vec3 camPos,
            PoseStack poseStack,
            MultiBufferSource bufferSource
    ) {
        Sm64LevelObjects.ZoneObjects objs = Sm64LevelObjects.getForZone(zone);
        Sm64BinaryMesh treeMesh = Sm64BinaryMesh.getActorMesh("bubbly_tree");
        if (treeMesh != null && !objs.trees().isEmpty()) {
            for (Sm64LevelObjects.TreeSpot tree : objs.trees()) {
                double wx = zone.origin.x + tree.relX();
                double wz = zone.origin.z + tree.relZ();
                // Authentic 1996 SM64 Y-axis billboard facing camera!
                float billboardYaw = (float) Math.toDegrees(Math.atan2(camPos.x - wx, camPos.z - wz));
                poseStack.pushPose();
                poseStack.translate(tree.relX(), tree.relY(), tree.relZ());
                poseStack.mulPose(Axis.YP.rotationDegrees(billboardYaw));
                renderMeshBatches(treeMesh, poseStack, bufferSource, false, false, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f, 0f, 0f, false);
                poseStack.popPose();
            }
        }

        Sm64BinaryMesh signMesh = Sm64BinaryMesh.getActorMesh("wooden_signpost");
        if (signMesh != null && !objs.signposts().isEmpty()) {
            for (Sm64LevelObjects.Signpost sign : objs.signposts()) {
                poseStack.pushPose();
                poseStack.translate(sign.relX(), sign.relY(), sign.relZ());
                poseStack.mulPose(Axis.YP.rotationDegrees(sign.yaw()));
                renderMeshBatches(signMesh, poseStack, bufferSource, false, false, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f, 0f, 0f, false);
                poseStack.popPose();
            }
        }

        // Authentic 1996 3D N64 Green Arrival Warp Pipe at Mario's Courtyard spawn (-1328, 260, 4664):
        // ONLY visible during the opening intro cutscene and retracts completely underground after Mario jumps out!
        if (zone == Sm64Dimension.Zone.COURTYARD && Sm64CutsceneController.isIntroPipeVisible()) {
            Sm64BinaryMesh pipeMesh = Sm64BinaryMesh.getActorMesh("warp_pipe");
            if (pipeMesh != null) {
                float sinkBlocks = Sm64CutsceneController.getIntroPipeSinkBlocks();
                poseStack.pushPose();
                poseStack.translate(
                        -1328.0 / Sm64Dimension.SM64_SCALE,
                        260.0 / Sm64Dimension.SM64_SCALE - 0.15 - sinkBlocks,
                        4664.0 / Sm64Dimension.SM64_SCALE
                );
                poseStack.scale(0.65f, 0.55f, 0.65f);
                renderMeshBatches(pipeMesh, poseStack, bufferSource, false, false, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f, 0f, 0f, false);
                poseStack.popPose();
            }
        }
    }

    /**
     * Renders a compiled 1996 3D N64 actor mesh (.sm64actor) cleanly inside an EntityRenderer.
     */
    public static boolean renderActorMesh(
            String actorId,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            float tintR, float tintG, float tintB, float tintA
    ) {
        Sm64BinaryMesh mesh = Sm64BinaryMesh.getActorMesh(actorId);
        if (mesh == null || mesh.batches.length == 0) {
            return false;
        }
        boolean forceTranslucent = tintA < 0.99f;
        renderMeshBatches(mesh, poseStack, buffer, false, false, packedLight, tintR, tintG, tintB, tintA, 0.0f, 0.0f, forceTranslucent);
        renderMeshBatches(mesh, poseStack, buffer, false, true, packedLight, tintR, tintG, tintB, tintA, 0.0f, 0.0f, forceTranslucent);
        renderMeshBatches(mesh, poseStack, buffer, true, false, packedLight, tintR, tintG, tintB, tintA, 0.0f, 0.0f, forceTranslucent);
        renderMeshBatches(mesh, poseStack, buffer, true, true, packedLight, tintR, tintG, tintB, tintA, 0.0f, 0.0f, forceTranslucent);
        return true;
    }

    private static void renderMeshBatches(
            Sm64BinaryMesh mesh,
            PoseStack poseStack,
            MultiBufferSource buffer,
            boolean translucentPass,
            boolean decalPass,
            int packedLight,
            float tintR, float tintG, float tintB, float tintA,
            float scrollU, float scrollV,
            boolean forceTranslucent
    ) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        for (Sm64BinaryMesh.Batch batch : mesh.batches) {
            boolean isTrans = (batch.layer == Sm64BinaryMesh.LAYER_TRANSLUCENT
                    || batch.layer == Sm64BinaryMesh.LAYER_TRANSPARENT_DECAL);
            boolean isDecal = (batch.layer == Sm64BinaryMesh.LAYER_OPAQUE_DECAL
                    || batch.layer == Sm64BinaryMesh.LAYER_TRANSPARENT_DECAL);
            if (isTrans != translucentPass || isDecal != decalPass) {
                continue;
            }
            if (batch.triCount <= 0) {
                continue;
            }

            ResourceLocation tex = mesh.resolveTexture(batch.texIdx);
            RenderType rt = (isTrans || forceTranslucent)
                    ? RenderType.entityTranslucent(tex)
                    : RenderType.entityCutoutNoCull(tex);
            VertexConsumer vc = buffer.getBuffer(rt);

            float[] xyz = batch.xyz;
            float[] uv = batch.uv;
            float[] nrm = batch.nrm;
            byte[] rgba = batch.rgba;
            // Only scroll animated water (LAYER_TRANSLUCENT), never decals!
            float uAdd = (batch.layer == Sm64BinaryMesh.LAYER_TRANSLUCENT) ? scrollU : 0.0f;
            float vAdd = (batch.layer == Sm64BinaryMesh.LAYER_TRANSLUCENT) ? scrollV : 0.0f;

            for (int t = 0; t < batch.triCount; t++) {
                int vBase = t * 3;
                emitVert(vc, pose, normal, xyz, uv, nrm, rgba, vBase, tintR, tintG, tintB, tintA, packedLight, uAdd, vAdd);
                emitVert(vc, pose, normal, xyz, uv, nrm, rgba, vBase + 1, tintR, tintG, tintB, tintA, packedLight, uAdd, vAdd);
                emitVert(vc, pose, normal, xyz, uv, nrm, rgba, vBase + 2, tintR, tintG, tintB, tintA, packedLight, uAdd, vAdd);
                emitVert(vc, pose, normal, xyz, uv, nrm, rgba, vBase + 2, tintR, tintG, tintB, tintA, packedLight, uAdd, vAdd);
            }
        }
    }

    private static void emitVert(
            VertexConsumer vc,
            Matrix4f pose,
            Matrix3f normal,
            float[] xyz,
            float[] uv,
            float[] nrm,
            byte[] rgba,
            int vIdx,
            float tintR, float tintG, float tintB, float tintA,
            int packedLight,
            float uAdd, float vAdd
    ) {
        int i3 = vIdx * 3;
        int i2 = vIdx * 2;
        int i4 = vIdx * 4;

        int r = clampByte((int) ((rgba[i4] & 0xFF) * tintR));
        int g = clampByte((int) ((rgba[i4 + 1] & 0xFF) * tintG));
        int b = clampByte((int) ((rgba[i4 + 2] & 0xFF) * tintB));
        int a = clampByte((int) ((rgba[i4 + 3] & 0xFF) * tintA));

        vc.vertex(pose, xyz[i3], xyz[i3 + 1], xyz[i3 + 2])
                .color(r, g, b, a)
                .uv(uv[i2] + uAdd, uv[i2 + 1] + vAdd)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(packedLight)
                .normal(normal, nrm[i3], nrm[i3 + 1], nrm[i3 + 2])
                .endVertex();
    }

    private static int clampByte(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }
}
