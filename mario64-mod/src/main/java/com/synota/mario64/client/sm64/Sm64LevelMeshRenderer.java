package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64StageRegistry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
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
import org.joml.Quaternionf;

import java.util.function.Function;

/**
 * Zero-mixin 1:1 1996 Super Mario 64 level, skybox, billboard-tree, waving-flag, signpost & intro actor renderer!
 *  - Renders the authentic 1996 SM64 water_skybox panorama in AFTER_SKY with a seamless solid zenith blue dome!
 *  - Renders smooth-sloped 1:1 N64 level meshes in AFTER_SOLID_BLOCKS & AFTER_TRANSLUCENT_BLOCKS
 *  - Uses native RenderStateShard.POLYGON_OFFSET_LAYERING + COLOR_WRITE (no depth-write) for shadow decals so
 *    Z-fighting on the Courtyard wooden bridge, carpets, sun compass, and tree shadows is physically impossible!
 *  - Renders all 4 animated 4-bone waving Castle Flags (castle_flag.sm64skel), camera-facing billboard bubbly
 *    trees, grounded wooden signposts, and 3D intro Princess Peach & Lakitu Cameraman!
 * 100% compatible with Vanilla, Embeddium, and Oculus shaders!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Sm64LevelMeshRenderer {
    private Sm64LevelMeshRenderer() {}

    /** Custom N64 ZMODE_DEC RenderTypes using built-in POLYGON_OFFSET_LAYERING so endBatch() never resets polygonOffset! */
    private static final class Sm64DecalRenderTypes extends RenderType {
        private Sm64DecalRenderTypes() {
            super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, false, () -> {}, () -> {});
        }

        private static final Function<ResourceLocation, RenderType> DECAL_TRANSLUCENT = Util.memoize(tex ->
                RenderType.create(
                        "sm64_decal_translucent",
                        DefaultVertexFormat.NEW_ENTITY,
                        VertexFormat.Mode.QUADS,
                        256,
                        true,
                        true,
                        RenderType.CompositeState.builder()
                                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                                .setTextureState(new RenderStateShard.TextureStateShard(tex, false, false))
                                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                                .setCullState(NO_CULL)
                                .setLightmapState(LIGHTMAP)
                                .setOverlayState(OVERLAY)
                                .setLayeringState(POLYGON_OFFSET_LAYERING)
                                .setWriteMaskState(COLOR_WRITE)
                                .createCompositeState(false)
                )
        );

        private static final Function<ResourceLocation, RenderType> DECAL_OPAQUE = Util.memoize(tex ->
                RenderType.create(
                        "sm64_decal_opaque",
                        DefaultVertexFormat.NEW_ENTITY,
                        VertexFormat.Mode.QUADS,
                        256,
                        true,
                        false,
                        RenderType.CompositeState.builder()
                                .setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                                .setTextureState(new RenderStateShard.TextureStateShard(tex, false, false))
                                .setTransparencyState(NO_TRANSPARENCY)
                                .setCullState(NO_CULL)
                                .setLightmapState(LIGHTMAP)
                                .setOverlayState(OVERLAY)
                                .setLayeringState(POLYGON_OFFSET_LAYERING)
                                .createCompositeState(false)
                )
        );
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }

        RenderLevelStageEvent.Stage stage = event.getStage();
        Vec3 camPos = event.getCamera().getPosition();
        Sm64StageRegistry.StageDef stageDef = Sm64StageRegistry.detectStage(camPos.x, camPos.z);
        Sm64Dimension.Zone zone = Sm64Dimension.detectZone(camPos.x, camPos.z);

        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            renderSm64Skybox(event.getPoseStack(), mc.renderBuffers().bufferSource(), stageDef);
            return;
        }

        boolean solidPass = stage == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS;
        boolean translucentPass = stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS;
        if (!solidPass && !translucentPass) {
            return;
        }

        Sm64BinaryMesh mesh = Sm64BinaryMesh.getLevelMesh(stageDef.meshId());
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
        poseStack.translate(stageDef.origin().x - camPos.x, stageDef.origin().y - camPos.y, stageDef.origin().z - camPos.z);

        // Pass 1: Non-decal geometry (solid/cutout in solidPass, water/glass in translucentPass)
        renderMeshBatches(mesh, poseStack, bufferSource, translucentPass, false, LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f, scrollU, scrollV, false);
        bufferSource.endBatch();

        // Pass 2: True N64 ZMODE_DEC hardware polygon-offset decals (zero bridge/carpet/shadow Z-fighting!)
        renderMeshBatches(mesh, poseStack, bufferSource, translucentPass, true, LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f, 0.0f, 0.0f, false);
        bufferSource.endBatch();

        if (solidPass) {
            renderZoneDynamicObjects(zone, camPos, event.getCamera().rotation(), event.getPartialTick(), poseStack, bufferSource);
            bufferSource.endBatch();
        }
        if (translucentPass) {
            renderIntroCutsceneActors(zone, camPos, event.getCamera().rotation(), event.getPartialTick(), poseStack, bufferSource);
            bufferSource.endBatch();
        }

        poseStack.popPose();
    }

    /**
     * Renders ANY of the 10 authentic 1996 SM64 skyboxes (water, cloud_floor, ccm, clouds, bbh, ssl,
     * bidw, bitfs, bits, wdw) + matched zenith/nadir solid dome caps (zero radial streaks overhead!).
     */
    private static void renderSm64Skybox(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Sm64StageRegistry.StageDef stageDef) {
        String skyId = stageDef.skyboxId();
        boolean isIndoor = (skyId == null || skyId.isEmpty());
        ResourceLocation whiteTex = Sm64RomTextureLoader.getWhiteTexture();
        ResourceLocation skyTex = isIndoor ? whiteTex : Sm64RomTextureLoader.getSkyboxTexture(skyId);
        if (skyTex == null) {
            skyTex = whiteTex;
        }
        int skyR = isIndoor ? 26 : 255;
        int skyG = isIndoor ? 30 : 255;
        int skyB = isIndoor ? 40 : 255;

        // Matched zenith & nadir dome colors per N64 skybox so top/bottom seams blend smoothly!
        int[] zenNad = switch (isIndoor ? "" : skyId) {
            case "cloud_floor" -> new int[]{110, 175, 255, 232, 238, 250};
            case "ccm" -> new int[]{155, 195, 240, 210, 225, 240};
            case "ssl" -> new int[]{245, 210, 150, 215, 165, 95};
            case "bbh" -> new int[]{16, 18, 36, 12, 14, 28};
            case "bidw" -> new int[]{36, 18, 48, 20, 12, 30};
            case "bitfs" -> new int[]{95, 22, 10, 130, 35, 12};
            case "bits" -> new int[]{42, 28, 72, 24, 18, 48};
            case "wdw" -> new int[]{140, 180, 225, 95, 125, 160};
            case "clouds" -> new int[]{96, 156, 255, 195, 218, 250};
            case "water" -> new int[]{80, 134, 255, 64, 148, 238};
            default -> new int[]{26, 30, 40, 26, 30, 40};
        };
        int zenR = zenNad[0], zenG = zenNad[1], zenB = zenNad[2];
        int nadR = zenNad[3], nadG = zenNad[4], nadB = zenNad[5];

        RenderSystem.depthMask(false);
        poseStack.pushPose();
        Matrix4f pose = poseStack.last().pose();
        Matrix3f norm = poseStack.last().normal();

        final int slices = 24;
        final float radius = 190.0f;
        final float yBot = -95.0f;
        final float yTop = 148.0f;
        final float uRepeats = 2.0f;

        // 1. Panoramic skybox cylinder wall (sample v=0.06..0.98 so top edge blends smoothly into pure sky blue!)
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(skyTex));
        for (int i = 0; i < slices; i++) {
            float a0 = (float) (2.0 * Math.PI * i / slices);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / slices);
            float x0 = Mth.cos(a0) * radius;
            float z0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius;
            float z1 = Mth.sin(a1) * radius;
            float u0 = (i / (float) slices) * uRepeats;
            float u1 = ((i + 1) / (float) slices) * uRepeats;

            emitSkyVert(vc, pose, norm, x0, yBot, z0, u0, 0.98f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x1, yBot, z1, u1, 0.98f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x1, yTop, z1, u1, 0.04f, skyR, skyG, skyB);
            emitSkyVert(vc, pose, norm, x0, yTop, z0, u0, 0.04f, skyR, skyG, skyB);
        }
        bufferSource.endBatch();

        // 2. Seamless solid-color zenith & nadir dome caps (ZERO radial cloud streaks when looking straight up!)
        VertexConsumer capVc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(whiteTex));
        for (int i = 0; i < slices; i++) {
            float a0 = (float) (2.0 * Math.PI * i / slices);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / slices);
            float x0 = Mth.cos(a0) * radius;
            float z0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius;
            float z1 = Mth.sin(a1) * radius;

            // Zenith cap (smooth solid N64 sky blue!)
            emitSkyVert(capVc, pose, norm, x0, yTop - 0.5f, z0, 0.5f, 0.5f, zenR, zenG, zenB);
            emitSkyVert(capVc, pose, norm, x1, yTop - 0.5f, z1, 0.5f, 0.5f, zenR, zenG, zenB);
            emitSkyVert(capVc, pose, norm, 0.0f, yTop + 55.0f, 0.0f, 0.5f, 0.5f, zenR, zenG, zenB);
            emitSkyVert(capVc, pose, norm, 0.0f, yTop + 55.0f, 0.0f, 0.5f, 0.5f, zenR, zenG, zenB);

            // Nadir cap
            emitSkyVert(capVc, pose, norm, 0.0f, yBot - 40.0f, 0.0f, 0.5f, 0.5f, nadR, nadG, nadB);
            emitSkyVert(capVc, pose, norm, 0.0f, yBot - 40.0f, 0.0f, 0.5f, 0.5f, nadR, nadG, nadB);
            emitSkyVert(capVc, pose, norm, x1, yBot + 0.5f, z1, 0.5f, 0.5f, nadR, nadG, nadB);
            emitSkyVert(capVc, pose, norm, x0, yBot + 0.5f, z0, 0.5f, 0.5f, nadR, nadG, nadB);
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
     * Renders true 1996 SM64 camera-facing billboard bubbly trees (GEO_BILLBOARD!), grounded wooden
     * signposts, all 4 animated 4-bone waving Castle Flags (castle_flag.sm64skel), and the opening-intro
     * retracting Green Arrival Warp Pipe!
     */
    private static void renderZoneDynamicObjects(
            Sm64Dimension.Zone zone,
            Vec3 camPos,
            Quaternionf camRot,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource
    ) {
        Sm64LevelObjects.ZoneObjects objs = Sm64LevelObjects.getForZone(zone);
        Sm64BinaryMesh treeMesh = Sm64BinaryMesh.getActorMesh("bubbly_tree");
        if (treeMesh != null && !objs.trees().isEmpty()) {
            for (Sm64LevelObjects.TreeSpot tree : objs.trees()) {
                double wx = zone.origin.x + tree.relX();
                double wz = zone.origin.z + tree.relZ();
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

        // All 4 iconic red-and-white Peach's Castle waving turret flags (castle_flag.sm64skel)!
        if (!objs.flags().isEmpty()) {
            float time30 = ((System.currentTimeMillis() % 100000L) / 1000.0f) * 30.0f;
            int idx = 0;
            for (Vec3 flagPos : objs.flags()) {
                poseStack.pushPose();
                poseStack.translate(flagPos.x, flagPos.y, flagPos.z);
                Sm64SkeletalActor.render(
                        "castle_flag", 0, time30 + idx * 9.0f,
                        poseStack, bufferSource, camRot,
                        LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f
                );
                poseStack.popPose();
                idx++;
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
     * Renders the authentic 1996 3D Opening Intro actors right inside Peach's Castle Courtyard:
     *  - 3D Princess Peach (peach.sm64skel) gently fading in over Peach's Castle while reading her letter!
     *  - 3D Lakitu Cameraman (lakitu_cameraman.sm64skel) swooping down into view to greet Mario!
     */
    private static void renderIntroCutsceneActors(
            Sm64Dimension.Zone zone,
            Vec3 camPos,
            Quaternionf camRot,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource
    ) {
        if (zone != Sm64Dimension.Zone.COURTYARD || !Sm64CutsceneController.isIntroActive()) {
            return;
        }
        float time30 = ((System.currentTimeMillis() % 100000L) / 1000.0f) * 30.0f;

        // 1. 3D Princess Peach (intro_peach.inc.c) fading softly in front of the camera over Peach's Castle!
        float peachAlpha = Sm64CutsceneController.getIntroPeachAlpha();
        if (peachAlpha > 0.02f) {
            Vec3 peachWorld = Sm64CutsceneController.getIntroPeachWorldPos(partialTick);
            if (peachWorld != null) {
                float faceYaw = (float) Math.toDegrees(Math.atan2(camPos.x - peachWorld.x, camPos.z - peachWorld.z));
                poseStack.pushPose();
                poseStack.translate(peachWorld.x - zone.origin.x, peachWorld.y - zone.origin.y, peachWorld.z - zone.origin.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(faceYaw));
                poseStack.scale(1.15f, 1.15f, 1.15f);
                Sm64SkeletalActor.render(
                        "peach", 10, 100.0f + time30 * 0.4f,
                        poseStack, bufferSource, camRot,
                        LightTexture.FULL_BRIGHT, 1.0f, 0.96f, 0.98f, peachAlpha
                );
                poseStack.popPose();
            }
        }

        // 2. 3D Lakitu Cameraman (lakitu_cameraman.sm64skel) hovering in front of Mario after pipe exit!
        Vec3 lakituWorld = Sm64CutsceneController.getIntroLakituWorldPos(partialTick);
        if (lakituWorld != null) {
            float faceYaw = (float) Math.toDegrees(Math.atan2(camPos.x - lakituWorld.x, camPos.z - lakituWorld.z));
            poseStack.pushPose();
            poseStack.translate(lakituWorld.x - zone.origin.x, lakituWorld.y - zone.origin.y, lakituWorld.z - zone.origin.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(faceYaw));
            poseStack.scale(1.05f, 1.05f, 1.05f);
            Sm64SkeletalActor.render(
                    "lakitu_cameraman", 0, time30,
                    poseStack, bufferSource, camRot,
                    LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f
            );
            poseStack.popPose();
        }
    }

    /**
     * Renders a compiled 1996 3D N64 actor mesh (.sm64actor) cleanly inside an EntityRenderer or GUI screen.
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
            RenderType rt;
            if (isDecal) {
                rt = (isTrans || forceTranslucent)
                        ? Sm64DecalRenderTypes.DECAL_TRANSLUCENT.apply(tex)
                        : Sm64DecalRenderTypes.DECAL_OPAQUE.apply(tex);
            } else {
                rt = (isTrans || forceTranslucent)
                        ? RenderType.entityTranslucent(tex)
                        : RenderType.entityCutoutNoCull(tex);
            }
            VertexConsumer vc = buffer.getBuffer(rt);

            float[] xyz = batch.xyz;
            float[] uv = batch.uv;
            byte[] rgba = batch.rgba;
            float uAdd = (batch.layer == Sm64BinaryMesh.LAYER_TRANSLUCENT) ? scrollU : 0.0f;
            float vAdd = (batch.layer == Sm64BinaryMesh.LAYER_TRANSLUCENT) ? scrollV : 0.0f;

            for (int t = 0; t < batch.triCount; t++) {
                int vBase = t * 3;
                emitVert(vc, pose, normal, xyz, uv, rgba, vBase, tintR, tintG, tintB, tintA, packedLight, uAdd, vAdd);
                emitVert(vc, pose, normal, xyz, uv, rgba, vBase + 1, tintR, tintG, tintB, tintA, packedLight, uAdd, vAdd);
                emitVert(vc, pose, normal, xyz, uv, rgba, vBase + 2, tintR, tintG, tintB, tintA, packedLight, uAdd, vAdd);
                emitVert(vc, pose, normal, xyz, uv, rgba, vBase + 2, tintR, tintG, tintB, tintA, packedLight, uAdd, vAdd);
            }
        }
    }

    private static void emitVert(
            VertexConsumer vc,
            Matrix4f pose,
            Matrix3f normal,
            float[] xyz,
            float[] uv,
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

        // Uniform upward normal (0, 1, 0): authentic N64 lighting is already baked into vertex RGB, so
        // Minecraft's directional entity lighting NEVER darkens 180-deg rotated double doors or flipped actors!
        vc.vertex(pose, xyz[i3], xyz[i3 + 1], xyz[i3 + 2])
                .color(r, g, b, a)
                .uv(uv[i2] + uAdd, uv[i2 + 1] + vAdd)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(packedLight)
                .normal(normal, 0.0f, 1.0f, 0.0f)
                .endVertex();
    }

    private static int clampByte(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }
}
