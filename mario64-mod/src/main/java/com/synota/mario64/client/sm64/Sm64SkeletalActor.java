package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Authentic 1996 Super Mario 64 Hierarchical Skeletal Animation Evaluator & Renderer (.sm64skel)!
 * Parses and plays exact N64 GeoLayout bone hierarchies + struct Animation keyframe tables
 * (including GEO_BILLBOARD body spheres for Goomba, Bob-omb, and King Bob-omb) with smooth
 * sub-frame shortest-arc interpolation and zero-mixin Embeddium/Oculus-safe degenerate quads!
 */
public final class Sm64SkeletalActor {
    private static final float S16_TO_RAD = (float) (Math.PI * 2.0 / 65536.0);
    private static final float SM64_TO_MC = 1.0f / 110.0f;

    private static final int ANIM_FLAG_NOLOOP = 0x01;
    private static final int ANIM_FLAG_HOR_TRANS = 0x08;  // N64: disables horizontal -> Y-only trans
    private static final int ANIM_FLAG_VERT_TRANS = 0x10; // N64: disables vertical -> XZ-only trans
    private static final int ANIM_FLAG_DISABLED = 0x20;
    private static final int ANIM_FLAG_NO_TRANS = 0x40;

    public static final class BoneNode {
        public final int parent;
        public final float ox, oy, oz;
        public final boolean animated;
        public final boolean billboard;
        public final Sm64BinaryMesh.Batch[] batches;

        BoneNode(int parent, float ox, float oy, float oz, boolean animated, boolean billboard, Sm64BinaryMesh.Batch[] batches) {
            this.parent = parent;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.animated = animated;
            this.billboard = billboard;
            this.batches = batches;
        }
    }

    public static final class AnimClip {
        public final int flags;
        public final int yDiv;
        public final int startFrame;
        public final int loopStart;
        public final int loopEnd;
        public final short[] values;
        public final int[] indices;

        AnimClip(int flags, int yDiv, int startFrame, int loopStart, int loopEnd, short[] values, int[] indices) {
            this.flags = flags;
            this.yDiv = yDiv;
            this.startFrame = startFrame;
            this.loopStart = loopStart;
            this.loopEnd = loopEnd;
            this.values = values;
            this.indices = indices;
        }
    }

    private static final Map<String, Sm64SkeletalActor> CACHE = new HashMap<>();

    public final float geoScale;
    public final Sm64BinaryMesh.TexDesc[] textures;
    public final BoneNode[] nodes;
    public final AnimClip[] anims;
    private ResourceLocation[] resolvedTextures;

    private Sm64SkeletalActor(float geoScale, Sm64BinaryMesh.TexDesc[] textures, BoneNode[] nodes, AnimClip[] anims) {
        this.geoScale = geoScale;
        this.textures = textures;
        this.nodes = nodes;
        this.anims = anims;
    }

    public static Sm64SkeletalActor get(String actorId) {
        return CACHE.computeIfAbsent(actorId, id -> {
            ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64/actors/" + id + ".sm64skel");
            String cp = "/assets/mario64_dimension/sm64/actors/" + id + ".sm64skel";
            return load(rl, cp);
        });
    }

    private ResourceLocation resolveTexture(int texIdx) {
        if (texIdx < 0 || texIdx >= textures.length) {
            return Sm64RomTextureLoader.getWhiteTexture();
        }
        if (resolvedTextures == null) {
            resolvedTextures = new ResourceLocation[textures.length];
        }
        ResourceLocation loc = resolvedTextures[texIdx];
        if (loc == null) {
            loc = Sm64RomTextureLoader.getTexture(textures[texIdx]);
            resolvedTextures[texIdx] = loc;
        }
        return loc;
    }

    /**
     * Evaluates the SM64 bone hierarchy at the given 30Hz animation frame and renders all bones!
     * Returns true if the skeletal actor loaded and rendered cleanly.
     */
    public static boolean render(
            String actorId,
            int animIdx,
            float animFrame30Hz,
            PoseStack poseStack,
            MultiBufferSource buffer,
            Quaternionf cameraOrientation,
            int packedLight,
            float tintR, float tintG, float tintB, float tintA
    ) {
        Sm64SkeletalActor skel = get(actorId);
        if (skel == null || skel.nodes.length == 0) {
            return false;
        }
        skel.renderPose(animIdx, animFrame30Hz, poseStack, buffer, cameraOrientation, packedLight, tintR, tintG, tintB, tintA);
        return true;
    }

    private void renderPose(
            int animIdx,
            float rawFrame,
            PoseStack poseStack,
            MultiBufferSource buffer,
            Quaternionf cameraOrientation,
            int packedLight,
            float tintR, float tintG, float tintB, float tintA
    ) {
        AnimClip clip = (anims.length > 0) ? anims[Mth.clamp(animIdx, 0, anims.length - 1)] : null;
        int f0 = 0;
        int f1 = 0;
        float frac = 0.0f;
        boolean animEnabled = clip != null && (clip.flags & ANIM_FLAG_DISABLED) == 0 && clip.indices.length >= 6 && clip.values.length > 0;

        if (animEnabled) {
            int loopLen = Math.max(1, clip.loopEnd - clip.loopStart);
            boolean noLoop = (clip.flags & ANIM_FLAG_NOLOOP) != 0;
            float frame;
            if (noLoop) {
                frame = Mth.clamp(rawFrame, 0.0f, Math.max(0, clip.loopEnd - 1));
                f0 = (int) Math.floor(frame);
                f1 = Math.min(Math.max(0, clip.loopEnd - 1), f0 + 1);
            } else {
                float wrapped = rawFrame % loopLen;
                if (wrapped < 0.0f) wrapped += loopLen;
                frame = clip.loopStart + wrapped;
                f0 = (int) Math.floor(frame);
                f1 = clip.loopStart + ((f0 - clip.loopStart + 1) % loopLen);
            }
            frac = frame - (float) Math.floor(frame);
        }

        Matrix4f basePose = poseStack.last().pose();
        Matrix4f[] worldMats = new Matrix4f[nodes.length];
        Matrix3f tmpNorm = new Matrix3f();
        Matrix4f local = new Matrix4f();
        Vector3f tmpPos = new Vector3f();
        Vector3f tmpCol = new Vector3f();

        int attrCursor = 0;
        boolean firstAnimated = true;
        float transScale = geoScale * SM64_TO_MC;
        boolean forceTranslucent = tintA < 0.99f;

        for (int i = 0; i < nodes.length; i++) {
            BoneNode node = nodes[i];
            Matrix4f parentMat = (node.parent >= 0 && node.parent < i) ? worldMats[node.parent] : basePose;

            if (node.billboard) {
                // Authentic N64 GEO_BILLBOARD: preserve parent world position & uniform scale, face camera!
                parentMat.getTranslation(tmpPos);
                parentMat.getColumn(0, tmpCol);
                float uniformScale = Math.max(0.01f, tmpCol.length());
                Matrix4f bb = new Matrix4f()
                        .translation(tmpPos)
                        .rotate(cameraOrientation)
                        .rotate(Axis.YP.rotationDegrees(180.0f))
                        .scale(uniformScale);
                worldMats[i] = bb;
            } else if (node.animated && animEnabled) {
                float tx = 0.0f, ty = 0.0f, tz = 0.0f;
                if (firstAnimated) {
                    firstAnimated = false;
                    int fl = clip.flags;
                    if ((fl & ANIM_FLAG_HOR_TRANS) != 0) {
                        // Y translation only
                        attrCursor += 2;
                        ty = sampleLinear(clip, attrCursor, f0, f1, frac) * transScale;
                        attrCursor += 4;
                    } else if ((fl & ANIM_FLAG_VERT_TRANS) != 0) {
                        // XZ translation only
                        tx = sampleLinear(clip, attrCursor, f0, f1, frac) * transScale;
                        attrCursor += 4;
                        tz = sampleLinear(clip, attrCursor, f0, f1, frac) * transScale;
                        attrCursor += 2;
                    } else if ((fl & ANIM_FLAG_NO_TRANS) != 0) {
                        attrCursor += 6;
                    } else {
                        tx = sampleLinear(clip, attrCursor, f0, f1, frac) * transScale;
                        attrCursor += 2;
                        ty = sampleLinear(clip, attrCursor, f0, f1, frac) * transScale;
                        attrCursor += 2;
                        tz = sampleLinear(clip, attrCursor, f0, f1, frac) * transScale;
                        attrCursor += 2;
                    }
                }

                float rx = sampleAngleRad(clip, attrCursor, f0, f1, frac);
                attrCursor += 2;
                float ry = sampleAngleRad(clip, attrCursor, f0, f1, frac);
                attrCursor += 2;
                float rz = sampleAngleRad(clip, attrCursor, f0, f1, frac);
                attrCursor += 2;

                // Exact N64 mtxf_rotate_xyz_and_translate: T(o + t) * Rz * Ry * Rx!
                local.identity()
                        .translate(node.ox + tx, node.oy + ty, node.oz + tz)
                        .rotateZ(rz)
                        .rotateY(ry)
                        .rotateX(rx);
                worldMats[i] = new Matrix4f(parentMat).mul(local);
            } else {
                local.identity().translate(node.ox, node.oy, node.oz);
                worldMats[i] = new Matrix4f(parentMat).mul(local);
            }

            if (node.batches.length > 0) {
                Matrix4f mat = worldMats[i];
                mat.normal(tmpNorm);
                for (Sm64BinaryMesh.Batch batch : node.batches) {
                    if (batch.triCount <= 0) {
                        continue;
                    }
                    boolean isTrans = batch.layer == Sm64BinaryMesh.LAYER_TRANSLUCENT;
                    ResourceLocation tex = resolveTexture(batch.texIdx);
                    RenderType rt = (isTrans || forceTranslucent)
                            ? RenderType.entityTranslucent(tex)
                            : RenderType.entityCutoutNoCull(tex);
                    VertexConsumer vc = buffer.getBuffer(rt);

                    float[] xyz = batch.xyz;
                    float[] uv = batch.uv;
                    float[] nrm = batch.nrm;
                    byte[] rgba = batch.rgba;

                    for (int t = 0; t < batch.triCount; t++) {
                        int vb = t * 3;
                        emitVert(vc, mat, tmpNorm, xyz, uv, nrm, rgba, vb, tintR, tintG, tintB, tintA, packedLight);
                        emitVert(vc, mat, tmpNorm, xyz, uv, nrm, rgba, vb + 1, tintR, tintG, tintB, tintA, packedLight);
                        emitVert(vc, mat, tmpNorm, xyz, uv, nrm, rgba, vb + 2, tintR, tintG, tintB, tintA, packedLight);
                        emitVert(vc, mat, tmpNorm, xyz, uv, nrm, rgba, vb + 2, tintR, tintG, tintB, tintA, packedLight);
                    }
                }
            }
        }
    }

    private static short retrieveVal(AnimClip clip, int attrPos, int frame) {
        if (attrPos + 1 >= clip.indices.length) {
            return 0;
        }
        int len = clip.indices[attrPos];
        int base = clip.indices[attrPos + 1];
        int idx = (frame < len) ? (base + frame) : (base + Math.max(0, len - 1));
        if (idx < 0 || idx >= clip.values.length) {
            return 0;
        }
        return clip.values[idx];
    }

    private static float sampleLinear(AnimClip clip, int attrPos, int f0, int f1, float frac) {
        float v0 = retrieveVal(clip, attrPos, f0);
        float v1 = retrieveVal(clip, attrPos, f1);
        return v0 + (v1 - v0) * frac;
    }

    private static float sampleAngleRad(AnimClip clip, int attrPos, int f0, int f1, float frac) {
        short a0 = retrieveVal(clip, attrPos, f0);
        short a1 = retrieveVal(clip, attrPos, f1);
        // Shortest-arc signed 16-bit wrap interpolation!
        short delta = (short) (a1 - a0);
        return (a0 + delta * frac) * S16_TO_RAD;
    }

    private static void emitVert(
            VertexConsumer vc, Matrix4f pose, Matrix3f normal,
            float[] xyz, float[] uv, float[] nrm, byte[] rgba,
            int vIdx, float tintR, float tintG, float tintB, float tintA, int light
    ) {
        int i3 = vIdx * 3;
        int i2 = vIdx * 2;
        int i4 = vIdx * 4;
        int r = clampByte((int) ((rgba[i4] & 0xFF) * tintR));
        int g = clampByte((int) ((rgba[i4 + 1] & 0xFF) * tintG));
        int b = clampByte((int) ((rgba[i4 + 2] & 0xFF) * tintB));
        int a = clampByte((int) ((rgba[i4 + 3] & 0xFF) * tintA));
        // Unrotated world-up normal (0, 1, 0): authentic N64 lighting is already baked into vertex RGB, so
        // rotated skeletal bones (Koopa shell, limbs, Peach, Bob-omb) NEVER darken under MC directional light!
        vc.vertex(pose, xyz[i3], xyz[i3 + 1], xyz[i3 + 2])
                .color(r, g, b, a)
                .uv(uv[i2], uv[i2 + 1])
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(0.0f, 1.0f, 0.0f)
                .endVertex();
    }

    private static int clampByte(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }

    private static Sm64SkeletalActor load(ResourceLocation id, String classpathFallback) {
        try (InputStream raw = Sm64RomTextureLoader.openModResource(id, classpathFallback)) {
            if (raw == null) {
                Mario64Mod.LOGGER.error("[mario64_dimension] Missing skeletal SM64 actor: {}", id);
                return null;
            }
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)))) {
                byte m0 = in.readByte();
                byte m1 = in.readByte();
                byte m2 = in.readByte();
                byte m3 = in.readByte();
                if (m0 != 'S' || m1 != 'M' || m2 != '6' || m3 != 'S') {
                    throw new IOException("Invalid .sm64skel magic in " + id);
                }
                int version = in.readUnsignedShort();
                if (version != 1) {
                    throw new IOException("Unsupported .sm64skel version " + version);
                }
                float geoScale = in.readFloat();

                int texCount = in.readUnsignedShort();
                Sm64BinaryMesh.TexDesc[] textures = new Sm64BinaryMesh.TexDesc[texCount];
                for (int i = 0; i < texCount; i++) {
                    textures[i] = new Sm64BinaryMesh.TexDesc(
                            in.readInt(), in.readInt(),
                            in.readUnsignedShort(), in.readUnsignedShort(),
                            in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte(),
                            in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte()
                    );
                }

                int nodeCount = in.readUnsignedShort();
                BoneNode[] nodes = new BoneNode[nodeCount];
                for (int i = 0; i < nodeCount; i++) {
                    int parent = in.readShort();
                    float ox = in.readFloat();
                    float oy = in.readFloat();
                    float oz = in.readFloat();
                    int nflags = in.readUnsignedByte();
                    boolean animated = (nflags & 1) != 0;
                    boolean billboard = (nflags & 2) != 0;
                    int batchCount = in.readUnsignedShort();
                    Sm64BinaryMesh.Batch[] batches = new Sm64BinaryMesh.Batch[batchCount];
                    for (int b = 0; b < batchCount; b++) {
                        int texIdx = in.readShort();
                        int layer = in.readUnsignedByte();
                        boolean cull = in.readUnsignedByte() != 0;
                        int triCount = in.readInt();
                        int vCount = triCount * 3;
                        float[] xyz = new float[vCount * 3];
                        float[] uv = new float[vCount * 2];
                        float[] nrm = new float[vCount * 3];
                        byte[] rgba = new byte[vCount * 4];
                        for (int v = 0; v < vCount; v++) {
                            int i3 = v * 3, i2 = v * 2, i4 = v * 4;
                            xyz[i3] = in.readFloat();
                            xyz[i3 + 1] = in.readFloat();
                            xyz[i3 + 2] = in.readFloat();
                            uv[i2] = in.readFloat();
                            uv[i2 + 1] = in.readFloat();
                            nrm[i3] = in.readFloat();
                            nrm[i3 + 1] = in.readFloat();
                            nrm[i3 + 2] = in.readFloat();
                            rgba[i4] = in.readByte();
                            rgba[i4 + 1] = in.readByte();
                            rgba[i4 + 2] = in.readByte();
                            rgba[i4 + 3] = in.readByte();
                        }
                        batches[b] = new Sm64BinaryMesh.Batch(texIdx, layer, cull, triCount, xyz, uv, nrm, rgba);
                    }
                    nodes[i] = new BoneNode(parent, ox, oy, oz, animated, billboard, batches);
                }

                int animCount = in.readUnsignedShort();
                AnimClip[] anims = new AnimClip[animCount];
                for (int a = 0; a < animCount; a++) {
                    int flags = in.readShort();
                    int yDiv = in.readShort();
                    int start = in.readShort();
                    int loopStart = in.readShort();
                    int loopEnd = in.readShort();
                    int valCount = in.readInt();
                    short[] vals = new short[valCount];
                    for (int k = 0; k < valCount; k++) {
                        vals[k] = in.readShort();
                    }
                    int idxCount = in.readInt();
                    int[] idxs = new int[idxCount];
                    for (int k = 0; k < idxCount; k++) {
                        idxs[k] = in.readUnsignedShort();
                    }
                    anims[a] = new AnimClip(flags, yDiv, start, loopStart, loopEnd, vals, idxs);
                }

                Mario64Mod.LOGGER.info("[mario64_dimension] Loaded skeletal SM64 actor {} ({} nodes, {} anims, {} textures)",
                        id.getPath(), nodeCount, animCount, texCount);
                return new Sm64SkeletalActor(geoScale, textures, nodes, anims);
            }
        } catch (Exception ex) {
            Mario64Mod.LOGGER.error("[mario64_dimension] Failed to load skeletal SM64 actor {}: {}", id, ex.getMessage());
            return null;
        }
    }
}
