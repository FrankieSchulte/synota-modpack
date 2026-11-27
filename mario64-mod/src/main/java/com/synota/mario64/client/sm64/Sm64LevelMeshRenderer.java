package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Zero-mixin 1:1 1996 Super Mario 64 level & actor 3D triangle renderer!
 * Renders authentic smooth-sloped N64 geometry (Peach's Castle Grounds, Grand Lobby, Bob-omb Battlefield)
 * using standard RenderType.entityCutoutNoCull / entityTranslucent with degenerate quads (v0, v1, v2, v2)
 * inside RenderLevelStageEvent so it works cleanly with Vanilla, Embeddium, AND Oculus shaders!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Sm64LevelMeshRenderer {
    private Sm64LevelMeshRenderer() {}

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        boolean solidPass = stage == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS;
        boolean translucentPass = stage == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS;
        if (!solidPass && !translucentPass) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }

        Vec3 camPos = event.getCamera().getPosition();
        Sm64Dimension.Zone zone = Sm64Dimension.detectZone(camPos.z);
        Sm64BinaryMesh mesh = Sm64BinaryMesh.getLevelMesh(zone.meshId);
        if (mesh == null) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        // Gentle UV scroll on Peach's Castle moat water & waterfall!
        float scrollU = 0.0f;
        float scrollV = 0.0f;
        if (translucentPass && zone == Sm64Dimension.Zone.COURTYARD) {
            float t = ((System.currentTimeMillis() % 100000L) / 1000.0f);
            scrollU = (t * 0.06f) % 1.0f;
            scrollV = (t * 0.12f) % 1.0f;
        }

        poseStack.pushPose();
        poseStack.translate(zone.origin.x - camPos.x, zone.origin.y - camPos.y, zone.origin.z - camPos.z);
        renderMeshBatches(mesh, poseStack, bufferSource, translucentPass, LightTexture.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 1.0f, scrollU, scrollV);
        bufferSource.endBatch();
        poseStack.popPose();
    }

    /**
     * Renders a compiled 1996 3D N64 actor mesh (.sm64actor) cleanly inside an EntityRenderer.
     * Returns true if the actor mesh existed and was rendered, false if caller should fall back.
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
        renderMeshBatches(mesh, poseStack, buffer, false, packedLight, tintR, tintG, tintB, tintA, 0.0f, 0.0f, forceTranslucent);
        renderMeshBatches(mesh, poseStack, buffer, true, packedLight, tintR, tintG, tintB, tintA, 0.0f, 0.0f, forceTranslucent);
        return true;
    }

    private static void renderMeshBatches(
            Sm64BinaryMesh mesh,
            PoseStack poseStack,
            MultiBufferSource buffer,
            boolean translucentPass,
            int packedLight,
            float tintR, float tintG, float tintB, float tintA,
            float scrollU, float scrollV
    ) {
        renderMeshBatches(mesh, poseStack, buffer, translucentPass, packedLight, tintR, tintG, tintB, tintA, scrollU, scrollV, false);
    }

    private static void renderMeshBatches(
            Sm64BinaryMesh mesh,
            PoseStack poseStack,
            MultiBufferSource buffer,
            boolean translucentPass,
            int packedLight,
            float tintR, float tintG, float tintB, float tintA,
            float scrollU, float scrollV,
            boolean forceTranslucent
    ) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        for (Sm64BinaryMesh.Batch batch : mesh.batches) {
            boolean isTrans = batch.layer == Sm64BinaryMesh.LAYER_TRANSLUCENT;
            if (isTrans != translucentPass) {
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
            float uAdd = isTrans ? scrollU : 0.0f;
            float vAdd = isTrans ? scrollV : 0.0f;

            for (int t = 0; t < batch.triCount; t++) {
                int vBase = t * 3;
                // Emit triangle as degenerate quad (v0, v1, v2, v2) so RenderType QUADS mode works
                // identically across Vanilla, Embeddium, and Oculus shaders!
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
