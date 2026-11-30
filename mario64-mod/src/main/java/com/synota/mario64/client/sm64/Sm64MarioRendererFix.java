package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Dimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;

/**
 * Zero-mixin Embeddium/Oculus-safe Mario player renderer!
 * Retro64's built-in mCharRenderer uses a custom TRIANGLES RenderType without a TextureStateShard
 * (calling RenderSystem.setShaderTexture before buffering), which causes Mario's face, cap emblem,
 * and buttons to bind the wrong texture under Embeddium / Oculus batched rendering.
 *
 * By intercepting RenderPlayerEvent.Pre at HIGH priority inside mario64_dimension:mushroom_kingdom,
 * we read Retro64's EXACT live libsm64 MChar geometry buffers and draw Mario using a properly
 * registered ResourceLocation + RenderType.entityTranslucent(atlasId) with degenerate quads!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Sm64MarioRendererFix {
    private static final int MCHAR_VANISH_CAP_FLAG = 0x00000002;
    private static final float WHITE_PIXEL_U = 0.19886364f;
    private static final float WHITE_PIXEL_V = 0.109375f;

    private static boolean initAttempted = false;
    private static boolean available = false;

    private static Field selfMCharField;
    private static Field remoteMCharsField;
    private static Method getIsMCharMethod;
    private static Method remoteTickAllMethod;
    private static Method clientMCharTickMethod;

    private static Field mCharIdField;
    private static Field mCharStateField;
    private static Field mCharAnimInfoField;
    private static Field mCharAnimXRotField;
    private static Field mCharAnimYRotField;
    private static Field mCharAnimZRotField;
    private static Method mCharAnimUpdateMethod;
    private static Method mCharX;
    private static Method mCharY;
    private static Method mCharZ;
    private static Method mCharGetVertices;
    private static Method mCharGetColors;
    private static Method mCharGetUVs;
    private static Method mCharGetNormals;

    private static Field animInfoIdField;
    private static Field animInfoFrameField;
    private static Field animInfoYTransField;

    private static Field stateCurrentModelField;
    private static Field stateFlagsField;
    private static Field stateFaceAngleField;

    private static Method getTextureForModel;
    private static Method getTextureWidth;
    private static Method getTextureHeight;

    private static final Map<Integer, ResourceLocation> REGISTERED_ATLASES = new HashMap<>();
    private static int nextAtlasId = 1;

    // Multiplayer synced native MChar.animUpdate() override table for remote players!
    private record RemoteAnimOverride(short animId, short animFrame, short animYaw, long lastUpdateMs) {}
    private static final Map<Integer, RemoteAnimOverride> REMOTE_ANIM_OVERRIDES = new HashMap<>();

    private Sm64MarioRendererFix() {}

    public static void setRemoteAnimOverride(int playerEntityId, short animId, short animFrame, short animYaw) {
        if (animId < 0) {
            REMOTE_ANIM_OVERRIDES.remove(playerEntityId);
        } else {
            REMOTE_ANIM_OVERRIDES.put(playerEntityId, new RemoteAnimOverride(animId, animFrame, animYaw, System.currentTimeMillis()));
        }
    }

    public static void clearRemoteAnimOverrides() {
        REMOTE_ANIM_OVERRIDES.clear();
    }

    private static void ensureInit() {
        if (initAttempted) {
            return;
        }
        initAttempted = true;
        if (!ModList.get().isLoaded("retro64")) {
            return;
        }
        try {
            Class<?> envCls = Class.forName("com.dylanpdx.retro64.SM64EnvManager");
            selfMCharField = envCls.getField("selfMChar");

            Class<?> remoteCls = Class.forName("com.dylanpdx.retro64.RemoteMCharHandler");
            getIsMCharMethod = remoteCls.getMethod("getIsMChar", Player.class);
            remoteTickAllMethod = remoteCls.getMethod("tickAll");
            remoteMCharsField = remoteCls.getDeclaredField("mChars");
            remoteMCharsField.setAccessible(true);

            Class<?> clientEventsCls = Class.forName("com.dylanpdx.retro64.events.clientEvents");
            clientMCharTickMethod = clientEventsCls.getDeclaredMethod("mCharTick");
            clientMCharTickMethod.setAccessible(true);

            Class<?> mCharCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.MChar");
            mCharIdField = mCharCls.getField("id");
            mCharStateField = mCharCls.getField("state");
            mCharAnimInfoField = mCharCls.getField("animInfo");
            mCharAnimXRotField = mCharCls.getField("animXRot");
            mCharAnimYRotField = mCharCls.getField("animYRot");
            mCharAnimZRotField = mCharCls.getField("animZRot");
            mCharAnimUpdateMethod = mCharCls.getMethod("animUpdate");
            mCharX = mCharCls.getMethod("x");
            mCharY = mCharCls.getMethod("y");
            mCharZ = mCharCls.getMethod("z");
            mCharGetVertices = mCharCls.getMethod("getVertices");
            mCharGetColors = mCharCls.getMethod("getColors");
            mCharGetUVs = mCharCls.getMethod("getUVs");
            mCharGetNormals = mCharCls.getMethod("getNormals");

            Class<?> animInfoCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.AnimInfo");
            animInfoIdField = animInfoCls.getField("animID");
            animInfoFrameField = animInfoCls.getField("animFrame");
            animInfoYTransField = animInfoCls.getField("animYTrans");

            Class<?> stateCls = Class.forName("com.dylanpdx.retro64.sm64.libsm64.SM64MCharState");
            stateCurrentModelField = stateCls.getField("currentModel");
            stateFlagsField = stateCls.getField("flags");
            stateFaceAngleField = stateCls.getField("faceAngle");

            Class<?> texMgrCls = Class.forName("com.dylanpdx.retro64.textureManager");
            getTextureForModel = texMgrCls.getMethod("getTextureForModel", int.class, Player.class);
            getTextureWidth = texMgrCls.getMethod("getTextureWidth", int.class);
            getTextureHeight = texMgrCls.getMethod("getTextureHeight", int.class);

            available = true;
        } catch (Throwable t) {
            Mario64Mod.LOGGER.warn("[mario64_dimension] Sm64MarioRendererFix could not bind Retro64 handles: {}", t.getMessage());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (player == null || player.isSpectator() || !Sm64Dimension.isMushroomKingdom(player.level())) {
            return;
        }
        ensureInit();
        if (!available) {
            return;
        }

        try {
            if (!Boolean.TRUE.equals(getIsMCharMethod.invoke(null, player))) {
                return;
            }

            // Hide Mario cleanly inside the Green Warp Pipe before he emerges during the Opening Intro!
            if (player.isLocalPlayer() && Sm64CutsceneController.isMarioHiddenInPipe()) {
                event.setCanceled(true);
                return;
            }

            // Preserve Retro64's exact physics/animation tick inside RenderPlayerEvent.Pre before cancelling!
            boolean isInventoryPreview = (event.getPackedLight() == 15728880 && event.getPartialTick() == 1.0f);
            if (!player.isLocalPlayer()) {
                remoteTickAllMethod.invoke(null);
            } else if (!isInventoryPreview) {
                // Sync moving platforms & seesaws at exact sub-frame partialTick BEFORE libsm64 ticks Mario!
                Sm64DynamicCollision.syncMovingPlatformsForFrame(player.level(), player, event.getPartialTick());
                if (Retro64Bridge.isClimbingTree()) {
                    Object mCharClimb = resolveMChar(player);
                    Retro64Bridge.lockTreeClimbFrame(mCharClimb, player);
                } else {
                    clientMCharTickMethod.invoke(null);
                    Retro64Bridge.syncAudioVolume(Minecraft.getInstance());
                    if (Sm64CutsceneController.isDoorCutsceneActive()) {
                        Retro64Bridge.setMarioFaceAngle(Sm64CutsceneController.getActiveDoorFaceRad());
                    }
                }
            }

            Object mChar = resolveMChar(player);
            if (mChar == null || mCharIdField.getInt(mChar) == -1) {
                return;
            }

            // Authentic 1996 SM64 skeletal animation override via native libsm64 MChar.animUpdate()!
            // Renders pole/tree-climbing, handstand, heavy King Bob-omb carry/throw & Bob-omb carry/throw
            // natively for BOTH the local player AND remote friends in multiplayer!
            if (player.isLocalPlayer() && !isInventoryPreview && Retro64Bridge.hasMarioAnimOverride()) {
                applyNativeAnimOverride(mChar, Retro64Bridge.getOverrideAnimId(), Retro64Bridge.getOverrideAnimFrame(), Retro64Bridge.getOverrideAnimYawShort());
            } else if (!player.isLocalPlayer()) {
                RemoteAnimOverride rem = REMOTE_ANIM_OVERRIDES.get(player.getId());
                if (rem != null) {
                    if (System.currentTimeMillis() - rem.lastUpdateMs() > 900L) {
                        REMOTE_ANIM_OVERRIDES.remove(player.getId());
                    } else {
                        applyNativeAnimOverride(mChar, rem.animId(), rem.animFrame(), rem.animYaw());
                    }
                }
            }
            float[] verts = (float[]) mCharGetVertices.invoke(mChar);
            float[] colors = (float[]) mCharGetColors.invoke(mChar);
            float[] uvs = (float[]) mCharGetUVs.invoke(mChar);
            float[] norms = (float[]) mCharGetNormals.invoke(mChar);
            if (verts == null || colors == null || uvs == null || norms == null || verts.length < 9) {
                return;
            }

            Object state = mCharStateField.get(mChar);
            if (state == null) {
                return;
            }
            int modelIdx = stateCurrentModelField.getInt(state);
            int flags = stateFlagsField.getInt(state);
            float alpha = (flags & MCHAR_VANISH_CAP_FLAG) != 0 ? 0.3f : 1.0f;

            AbstractTexture rawTex = (AbstractTexture) getTextureForModel.invoke(null, modelIdx, player);
            if (rawTex == null) {
                return;
            }
            ResourceLocation atlasId = registerAtlasOnce(rawTex);
            float texW = (Float) getTextureWidth.invoke(null, modelIdx);
            float texH = (Float) getTextureHeight.invoke(null, modelIdx);
            float halfU = 0.5f / Math.max(1.0f, texW);
            float halfV = 0.5f / Math.max(1.0f, texH);

            PoseStack poseStack = event.getPoseStack();
            MultiBufferSource buffer = event.getMultiBufferSource();
            int packedLight = event.getPackedLight();
            int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0f);

            poseStack.pushPose();
            if (player.isLocalPlayer() && isInventoryPreview) {
                float faceAngle = stateFaceAngleField.getFloat(state);
                poseStack.mulPose(Axis.YP.rotation((float) Math.PI - faceAngle));
            }
            if (!player.isLocalPlayer()) {
                poseStack.translate(-player.getX(), -player.getY(), -player.getZ());
            } else {
                poseStack.translate(-(Float) mCharX.invoke(mChar), -(Float) mCharY.invoke(mChar), -(Float) mCharZ.invoke(mChar));
            }
            if (player.isCrouching()) {
                poseStack.translate(0.0, 0.125, 0.0);
            }
            if (player.isPassenger()) {
                poseStack.translate(0.0, 0.8, 0.0);
            }

            RenderType rt = alpha < 0.99f
                    ? RenderType.entityTranslucent(atlasId)
                    : RenderType.entityCutoutNoCull(atlasId);
            VertexConsumer vc = buffer.getBuffer(rt);
            Matrix4f poseMat = poseStack.last().pose();
            Matrix3f normMat = poseStack.last().normal();

            int uvIdx = 0;
            for (int i = 0; i + 8 < verts.length && uvIdx + 5 < uvs.length; i += 9, uvIdx += 6) {
                float u0 = uvs[uvIdx], v0 = uvs[uvIdx + 1];
                float u1 = uvs[uvIdx + 2], v1 = uvs[uvIdx + 3];
                float u2 = uvs[uvIdx + 4], v2 = uvs[uvIdx + 5];

                boolean untextured = (u0 == 1.0f || v0 == 1.0f || u1 == 1.0f || v1 == 1.0f || u2 == 1.0f || v2 == 1.0f);

                float r0, g0, b0, r1, g1, b1, r2, g2, b2;
                if (untextured) {
                    r0 = colors[i];     g0 = colors[i + 1]; b0 = colors[i + 2];
                    r1 = colors[i + 3]; g1 = colors[i + 4]; b1 = colors[i + 5];
                    r2 = colors[i + 6]; g2 = colors[i + 7]; b2 = colors[i + 8];
                    u0 = u1 = u2 = WHITE_PIXEL_U + halfU;
                    v0 = v1 = v2 = WHITE_PIXEL_V + halfV;
                } else {
                    // Textured faces (eyes, mustache, cap M emblem, overall buttons) draw full bright with atlas RGB!
                    r0 = g0 = b0 = 1.0f;
                    r1 = g1 = b1 = 1.0f;
                    r2 = g2 = b2 = 1.0f;
                    u0 += halfU; v0 += halfV;
                    u1 += halfU; v1 += halfV;
                    u2 += halfU; v2 += halfV;
                }

                // Degenerate quad (v0, v1, v2, v2) -> 100% compatible with Embeddium, Oculus & Vanilla QUADS!
                emitVert(vc, poseMat, normMat, verts[i],     verts[i + 1], verts[i + 2], r0, g0, b0, alpha, u0, v0, overlay, packedLight, norms[i],     norms[i + 1], norms[i + 2]);
                emitVert(vc, poseMat, normMat, verts[i + 3], verts[i + 4], verts[i + 5], r1, g1, b1, alpha, u1, v1, overlay, packedLight, norms[i + 3], norms[i + 4], norms[i + 5]);
                emitVert(vc, poseMat, normMat, verts[i + 6], verts[i + 7], verts[i + 8], r2, g2, b2, alpha, u2, v2, overlay, packedLight, norms[i + 6], norms[i + 7], norms[i + 8]);
                emitVert(vc, poseMat, normMat, verts[i + 6], verts[i + 7], verts[i + 8], r2, g2, b2, alpha, u2, v2, overlay, packedLight, norms[i + 6], norms[i + 7], norms[i + 8]);
            }

            poseStack.popPose();
            // Cancel RenderPlayerEvent.Pre so neither vanilla Steve nor Retro64's buggy unbound-texture renderer runs!
            event.setCanceled(true);
        } catch (Throwable ignored) {
        }
    }

    private static void applyNativeAnimOverride(Object mChar, short animId, short animFrame, short animYaw) {
        try {
            Object animInfo = mCharAnimInfoField.get(mChar);
            if (animInfo != null) {
                animInfoIdField.setShort(animInfo, animId);
                animInfoFrameField.setShort(animInfo, animFrame);
                animInfoYTransField.setShort(animInfo, (short) 189);
                mCharAnimXRotField.setShort(mChar, (short) 0);
                mCharAnimYRotField.setShort(mChar, animYaw);
                mCharAnimZRotField.setShort(mChar, (short) 0);
                mCharAnimUpdateMethod.invoke(mChar);
            }
        } catch (Throwable ignored) {
        }
    }

    private static Object resolveMChar(Player player) throws IllegalAccessException {
        if (player.isLocalPlayer()) {
            return selfMCharField.get(null);
        }
        Object mapObj = remoteMCharsField.get(null);
        if (mapObj instanceof Hashtable<?, ?> table) {
            return table.get(player);
        }
        return null;
    }

    private static ResourceLocation registerAtlasOnce(AbstractTexture tex) {
        int key = System.identityHashCode(tex);
        ResourceLocation existing = REGISTERED_ATLASES.get(key);
        if (existing != null) {
            return existing;
        }
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "sm64_mchar_atlas_" + (nextAtlasId++));
        Minecraft.getInstance().getTextureManager().register(id, tex);
        REGISTERED_ATLASES.put(key, id);
        return id;
    }

    private static void emitVert(
            VertexConsumer vc, Matrix4f pose, Matrix3f normal,
            float x, float y, float z,
            float r, float g, float b, float a,
            float u, float v,
            int overlay, int light,
            float nx, float ny, float nz
    ) {
        vc.vertex(pose, x, y, z)
                .color(r, g, b, a)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(normal, nx, ny, nz)
                .endVertex();
    }
}
