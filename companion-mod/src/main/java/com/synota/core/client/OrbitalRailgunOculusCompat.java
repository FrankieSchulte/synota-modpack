package com.synota.core.client;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.core.SynotaCore;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.joml.Matrix4f;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Clean Oculus / Iris shaderpack compatibility bridge for Orbital Railgun Reforged.
 *
 * <p>Orbital Railgun Reforged automatically disables its built-in {@code AFTER_TRANSLUCENT_BLOCKS}
 * PostChain whenever an Oculus/Iris shaderpack is active. This bridge takes over ONLY while both
 * {@code orbital_railgun} and an active Oculus shaderpack are in use, rendering the raymarched
 * orbital strike beam, chromatic aberration shockwave, and targeting HUD cleanly at
 * {@link RenderLevelStageEvent.Stage#AFTER_LEVEL} (after Bliss Shaders' final pass) with
 * NaN-safe depth guards and reconstructed camera view matrices.
 *
 * <p>Uses pure reflection so {@code synota_core} has zero hard compile-time dependency on
 * either {@code orbital_railgun} or {@code oculus}.
 */
public final class OrbitalRailgunOculusCompat {
    private static final ResourceLocation OCULUS_CHAIN_ID =
            ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "shaders/post/railgun_oculus.json");

    private static final Set<ResourceLocation> MODEL_VIEW_PASSES = Set.of(
            ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "strike_oculus"),
            ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "gui_oculus"),
            ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "chromatic_abjuration_oculus")
    );

    private static final Field PASSES_FIELD = findPassesField();

    private boolean initialized = false;
    private boolean modsPresent = false;
    private boolean chainReady = false;
    private boolean chainBroken = false;
    private boolean shaderpackActive = false;
    private int chainWidth = -1;
    private int chainHeight = -1;
    private float cameraRoll = 0.0f;
    private PostChain chain = null;

    // Reflection handles into Iris/Oculus & Orbital Railgun Reforged
    private Method irisGetInstance;
    private Method irisIsShaderPackInUse;

    private Method rgGetInstance;
    private Method rgIsStrikeActive;
    private Method rgGetStrikeDimension;
    private Method rgIsCharging;
    private Method rgGetStrikeSeconds;
    private Method rgGetChargeSeconds;
    private Method rgGetStrikePos;
    private Method rgGetHitPos;
    private Method rgGetHitKind;
    private Method rgGetTransientVisualStrikeRadius;
    private Method rgApplyColorUniforms;
    private Field rgDestructionDiameterField;

    public void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SimplePreparableReloadListener<Void>() {
            @Override
            protected Void prepare(ResourceManager rm, ProfilerFiller profiler) {
                return null;
            }

            @Override
            protected void apply(Void unused, ResourceManager rm, ProfilerFiller profiler) {
                chainBroken = false;
                if (isShaderpackActiveNow()) {
                    buildChain();
                } else {
                    teardown();
                }
            }
        });
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ensureReflection();
        if (!modsPresent) return;

        boolean nowActive = queryIrisActive();
        if (nowActive != shaderpackActive) {
            shaderpackActive = nowActive;
            chainBroken = false;
            if (shaderpackActive) {
                buildChain();
                SynotaCore.LOGGER.info("[Synota] Orbital Railgun Oculus shader bridge enabled.");
            } else {
                teardown();
            }
        } else if (shaderpackActive && !chainReady && !chainBroken) {
            buildChain();
        }
    }

    @SubscribeEvent
    public void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        this.cameraRoll = event.getRoll();
    }

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        teardown();
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (!modsPresent || !shaderpackActive || !chainReady || chain == null) return;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        try {
            Object state = rgGetInstance.invoke(null);
            if (state == null) return;

            boolean strikeActive = false;
            if (Boolean.TRUE.equals(rgIsStrikeActive.invoke(state))) {
                @SuppressWarnings("unchecked")
                ResourceKey<Level> strikeDim = (ResourceKey<Level>) rgGetStrikeDimension.invoke(state);
                strikeActive = strikeDim != null && strikeDim.equals(level.dimension());
            }
            boolean charging = Boolean.TRUE.equals(rgIsCharging.invoke(state));
            if (!strikeActive && !charging) return;

            resizeChainIfNeeded(mc);
            float partialTick = mc.isPaused() ? 0.0f : event.getPartialTick();
            float effectTime = strikeActive
                    ? ((Number) rgGetStrikeSeconds.invoke(state, partialTick)).floatValue()
                    : ((Number) rgGetChargeSeconds.invoke(state, partialTick)).floatValue();

            Vec3 targetPos = strikeActive
                    ? (Vec3) rgGetStrikePos.invoke(state)
                    : (Vec3) rgGetHitPos.invoke(state);
            if (targetPos == null) targetPos = Vec3.ZERO;

            Camera camera = event.getCamera();
            Vec3 camPos = camera.getPosition();
            float distance = (float) camPos.distanceTo(targetPos);

            Object hitKindObj = rgGetHitKind.invoke(state);
            int hitKindOrdinal = (hitKindObj instanceof Enum<?> e) ? e.ordinal() : 0;
            String hitKindName = (hitKindObj instanceof Enum<?> e) ? e.name() : "NONE";
            float isBlockHit = "NONE".equals(hitKindName) ? 0.0f : 1.0f;

            Matrix4f projMat = new Matrix4f(event.getProjectionMatrix());
            Matrix4f invProj = new Matrix4f(projMat).invert();
            Matrix4f viewMat = buildCameraViewMatrix(camera);

            List<PostPass> passes = getPasses();
            if (passes.isEmpty()) return;

            float strikeRadius = resolveStrikeRadius(state);
            applyUniforms(passes, viewMat, projMat, invProj, camPos, targetPos, distance,
                    effectTime, isBlockHit, strikeActive, charging, hitKindOrdinal, strikeRadius);

            if (rgApplyColorUniforms != null) {
                rgApplyColorUniforms.invoke(null, passes);
            }

            chain.process(partialTick);
            mc.getMainRenderTarget().bindWrite(false);
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Orbital Railgun Oculus bridge render error (disabling until reload): {}", t.toString());
            chainBroken = true;
            teardown();
        }
    }

    private Matrix4f buildCameraViewMatrix(Camera camera) {
        PoseStack ps = new PoseStack();
        ps.mulPose(Axis.ZP.rotationDegrees(cameraRoll));
        ps.mulPose(Axis.XP.rotationDegrees(camera.getXRot()));
        ps.mulPose(Axis.YP.rotationDegrees(camera.getYRot() + 180.0f));
        return new Matrix4f(ps.last().pose());
    }

    private float resolveStrikeRadius(Object state) {
        try {
            if (rgGetTransientVisualStrikeRadius != null) {
                Object optObj = rgGetTransientVisualStrikeRadius.invoke(state);
                if (optObj instanceof Optional<?> opt && opt.isPresent() && opt.get() instanceof Number n) {
                    float v = n.floatValue();
                    if (v > 0.0f && Float.isFinite(v)) return v;
                }
            }
            if (rgDestructionDiameterField != null) {
                Object cfgVal = rgDestructionDiameterField.get(null);
                if (cfgVal != null) {
                    Object raw = cfgVal.getClass().getMethod("get").invoke(cfgVal);
                    if (raw instanceof Number n) {
                        return Math.max(0.5f, n.floatValue() * 0.5f);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return 8.0f;
    }

    private void applyUniforms(
            List<PostPass> passes,
            Matrix4f viewMat,
            Matrix4f projMat,
            Matrix4f invProj,
            Vec3 camPos,
            Vec3 targetPos,
            float distance,
            float effectTime,
            float isBlockHit,
            boolean strikeActive,
            boolean selectionActive,
            int hitKindOrdinal,
            float strikeRadius
    ) {
        Minecraft mc = Minecraft.getInstance();
        float w = Math.max(1, mc.getMainRenderTarget().width);
        float h = Math.max(1, mc.getMainRenderTarget().height);

        for (PostPass pass : passes) {
            EffectInstance fx = pass.getEffect();
            if (fx == null) continue;
            ResourceLocation passName = ResourceLocation.tryParse(pass.getName());
            if (passName != null && MODEL_VIEW_PASSES.contains(passName)) {
                setMatrix(fx, "ModelViewMat", viewMat);
            }
            setMatrix(fx, "InverseTransformMatrix", invProj);
            setVec2(fx, "OutSize", w, h);
            setVec3(fx, "CameraPosition", camPos);
            setVec3(fx, "BlockPosition", targetPos);
            setFloat(fx, "iTime", effectTime);
            setFloat(fx, "Time", effectTime);
            setFloat(fx, "Distance", distance);
            setFloat(fx, "IsBlockHit", isBlockHit);
            setFloat(fx, "StrikeActive", strikeActive ? 1.0f : 0.0f);
            setFloat(fx, "SelectionActive", selectionActive ? 1.0f : 0.0f);
            setInt(fx, "HitKind", hitKindOrdinal);
            setFloat(fx, "StrikeRadius", strikeRadius);
        }
    }

    private void buildChain() {
        Minecraft mc = Minecraft.getInstance();
        teardown();
        if (mc.getMainRenderTarget() == null || mc.getResourceManager() == null) return;
        try {
            chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(), OCULUS_CHAIN_ID);
            chainReady = true;
            chainWidth = -1;
            chainHeight = -1;
            resizeChainIfNeeded(mc);
        } catch (Throwable t) {
            SynotaCore.LOGGER.error("[Synota] Failed creating Orbital Railgun Oculus PostChain: {}", t.toString());
            chainBroken = true;
            teardown();
        }
    }

    private void resizeChainIfNeeded(Minecraft mc) {
        if (chain == null || mc.getMainRenderTarget() == null) return;
        int w = mc.getMainRenderTarget().width;
        int h = mc.getMainRenderTarget().height;
        if (w > 0 && h > 0 && (w != chainWidth || h != chainHeight)) {
            chain.resize(w, h);
            chainWidth = w;
            chainHeight = h;
        }
    }

    private void teardown() {
        if (chain != null) {
            try {
                chain.close();
            } catch (Throwable ignored) {
            }
            chain = null;
        }
        chainReady = false;
        chainWidth = -1;
        chainHeight = -1;
    }

    @SuppressWarnings("unchecked")
    private List<PostPass> getPasses() {
        if (chain == null || PASSES_FIELD == null) return Collections.emptyList();
        try {
            Object val = PASSES_FIELD.get(chain);
            if (val instanceof List<?> list) {
                return (List<PostPass>) list;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    private boolean isShaderpackActiveNow() {
        ensureReflection();
        return modsPresent && queryIrisActive();
    }

    private boolean queryIrisActive() {
        if (irisGetInstance == null || irisIsShaderPackInUse == null) return false;
        try {
            Object api = irisGetInstance.invoke(null);
            return Boolean.TRUE.equals(irisIsShaderPackInUse.invoke(api));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void ensureReflection() {
        if (initialized) return;
        initialized = true;
        boolean hasRg = ModList.get().isLoaded("orbital_railgun");
        boolean hasOculus = ModList.get().isLoaded("oculus") || ModList.get().isLoaded("iris");
        if (!hasRg || !hasOculus) {
            modsPresent = false;
            return;
        }
        try {
            Class<?> irisApiCls = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            irisGetInstance = irisApiCls.getMethod("getInstance");
            irisIsShaderPackInUse = irisApiCls.getMethod("isShaderPackInUse");

            Class<?> stateCls = Class.forName("net.tysontheember.orbitalrailgun.client.railgun.RailgunState");
            rgGetInstance = stateCls.getMethod("getInstance");
            rgIsStrikeActive = stateCls.getMethod("isStrikeActive");
            rgGetStrikeDimension = stateCls.getMethod("getStrikeDimension");
            rgIsCharging = stateCls.getMethod("isCharging");
            rgGetStrikeSeconds = stateCls.getMethod("getStrikeSeconds", float.class);
            rgGetChargeSeconds = stateCls.getMethod("getChargeSeconds", float.class);
            rgGetStrikePos = stateCls.getMethod("getStrikePos");
            rgGetHitPos = stateCls.getMethod("getHitPos");
            rgGetHitKind = stateCls.getMethod("getHitKind");
            try {
                rgGetTransientVisualStrikeRadius = stateCls.getMethod("getTransientVisualStrikeRadius");
            } catch (NoSuchMethodException ignored) {
            }

            try {
                Class<?> uniformCls = Class.forName("net.tysontheember.orbitalrailgun.client.OrbitalShaderUniforms");
                rgApplyColorUniforms = uniformCls.getMethod("applyColorUniforms", List.class);
            } catch (Throwable ignored) {
            }

            try {
                Class<?> cfgCls = Class.forName("net.tysontheember.orbitalrailgun.config.OrbitalConfig");
                rgDestructionDiameterField = cfgCls.getField("DESTRUCTION_DIAMETER");
            } catch (Throwable ignored) {
            }

            modsPresent = true;
            shaderpackActive = queryIrisActive();
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Orbital Railgun Oculus bridge reflection setup skipped: {}", t.toString());
            modsPresent = false;
        }
    }

    private static Field findPassesField() {
        try {
            Field f = ObfuscationReflectionHelper.findField(PostChain.class, "f_110009_");
            f.setAccessible(true);
            return f;
        } catch (Throwable ignored) {
        }
        try {
            Field f = ObfuscationReflectionHelper.findField(PostChain.class, "passes");
            f.setAccessible(true);
            return f;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void setMatrix(EffectInstance fx, String name, Matrix4f mat) {
        Uniform u = fx.getUniform(name);
        if (u != null) u.set(mat);
    }

    private static void setVec3(EffectInstance fx, String name, Vec3 v) {
        Uniform u = fx.getUniform(name);
        if (u != null) u.set((float) v.x, (float) v.y, (float) v.z);
    }

    private static void setVec2(EffectInstance fx, String name, float a, float b) {
        Uniform u = fx.getUniform(name);
        if (u != null) u.set(a, b);
    }

    private static void setFloat(EffectInstance fx, String name, float v) {
        Uniform u = fx.getUniform(name);
        if (u != null) u.set(v);
    }

    private static void setInt(EffectInstance fx, String name, int v) {
        Uniform u = fx.getUniform(name);
        if (u != null) u.set(v);
    }
}
