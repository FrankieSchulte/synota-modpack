package com.synota.mario64.client.sm64;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.network.Sm64ParticlePacket;
import net.minecraft.client.Camera;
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
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Authentic 1996 Super Mario 64 ROM Billboard Particle Engine!
 * Decodes all 7 original N64 particle spritesheets (sparkle, walk_smoke, stomp_smoke,
 * explosion, flame, water_splash, water_bubble) directly from baserom.us.z64 and renders
 * them as smooth, camera-facing, zero-mixin quads right inside the SM64 dimension!
 */
@Mod.EventBusSubscriber(modid = Mario64Mod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Sm64ParticleManager {
    private static final int MAX_PARTICLES = 360;
    private static final Random RNG = new Random();
    private static final List<Particle> PARTICLES = new ArrayList<>();

    private static final class Particle {
        int type;
        double x, y, z;
        double px, py, pz;
        double vx, vy, vz;
        double gravity;
        double drag;
        float startScale;
        float endScale;
        float aspectY; // 2.0f for tall 32x64 water_splash, 1.0f for square 32x32 sprites
        int age;
        int maxAge;
        int r, g, b;
        float startAlpha;
        boolean loopAnim;
    }

    private Sm64ParticleManager() {}

    public static void clear() {
        PARTICLES.clear();
    }

    /** Spawns an authentic 1996 SM64 particle burst locally on the client! */
    public static void spawnBurst(int type, double x, double y, double z,
                                  int count, float spread, float scale, int tintRgb) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        int clampedCount = Math.max(1, Math.min(32, count));
        int tr = (tintRgb >> 16) & 0xFF;
        int tg = (tintRgb >> 8) & 0xFF;
        int tb = tintRgb & 0xFF;
        float sc = Math.max(0.15f, scale);

        switch (type) {
            case Sm64ParticlePacket.STOMP_SMOKE -> {
                // Iconic 1996 SM64 Ground Pound / Heavy Slam radial horizontal dust ring!
                int ring = Math.max(6, clampedCount);
                for (int i = 0; i < ring; i++) {
                    double ang = (Math.PI * 2.0 * i) / ring + (RNG.nextDouble() - 0.5) * 0.18;
                    double spd = (0.11 + RNG.nextDouble() * 0.05) * Math.max(0.5f, spread);
                    Particle p = alloc();
                    p.type = type;
                    p.x = p.px = x + Math.cos(ang) * 0.22;
                    p.y = p.py = y + 0.14;
                    p.z = p.pz = z + Math.sin(ang) * 0.22;
                    p.vx = Math.cos(ang) * spd;
                    p.vy = 0.015 + RNG.nextDouble() * 0.015;
                    p.vz = Math.sin(ang) * spd;
                    p.gravity = 0.0;
                    p.drag = 0.86;
                    p.startScale = 0.50f * sc;
                    p.endScale = 0.92f * sc;
                    p.aspectY = 1.0f;
                    p.age = 0;
                    p.maxAge = 10 + RNG.nextInt(4);
                    p.r = tr; p.g = tg; p.b = tb;
                    p.startAlpha = 0.92f;
                    p.loopAnim = false;
                }
            }
            case Sm64ParticlePacket.EXPLOSION -> {
                // Central expanding 7-frame 1996 Bob-omb / Cannon explosion billboard + surrounding smoke!
                Particle core = alloc();
                core.type = Sm64ParticlePacket.EXPLOSION;
                core.x = core.px = x;
                core.y = core.py = y + 0.45 * sc;
                core.z = core.pz = z;
                core.vx = 0; core.vy = 0.018; core.vz = 0;
                core.gravity = 0; core.drag = 0.95;
                core.startScale = 0.95f * sc;
                core.endScale = 2.65f * sc;
                core.aspectY = 1.0f;
                core.age = 0;
                core.maxAge = 14;
                core.r = 255; core.g = 255; core.b = 255;
                core.startAlpha = 1.0f;
                core.loopAnim = false;

                int puffs = Math.max(4, Math.min(12, clampedCount));
                for (int i = 0; i < puffs; i++) {
                    double ang = (Math.PI * 2.0 * i) / puffs + RNG.nextDouble() * 0.35;
                    double spd = (0.09 + RNG.nextDouble() * 0.09) * Math.max(0.6f, spread);
                    Particle p = alloc();
                    p.type = (i % 3 == 0) ? Sm64ParticlePacket.FLAME : Sm64ParticlePacket.WALK_SMOKE;
                    p.x = p.px = x + (RNG.nextDouble() - 0.5) * 0.35 * spread;
                    p.y = p.py = y + 0.25 + RNG.nextDouble() * 0.35;
                    p.z = p.pz = z + (RNG.nextDouble() - 0.5) * 0.35 * spread;
                    p.vx = Math.cos(ang) * spd;
                    p.vy = 0.04 + RNG.nextDouble() * 0.08;
                    p.vz = Math.sin(ang) * spd;
                    p.gravity = 0.002;
                    p.drag = 0.88;
                    p.startScale = 0.55f * sc;
                    p.endScale = 1.10f * sc;
                    p.aspectY = 1.0f;
                    p.age = 0;
                    p.maxAge = 12 + RNG.nextInt(6);
                    if (p.type == Sm64ParticlePacket.FLAME) {
                        p.r = 255; p.g = 175; p.b = 40;
                    } else {
                        p.r = 245; p.g = 245; p.b = 245;
                    }
                    p.startAlpha = 0.95f;
                    p.loopAnim = false;
                }
            }
            case Sm64ParticlePacket.WATER_SPLASH -> {
                // Tall 32x64 8-frame authentic 1996 SM64 water splash plume + water bubble droplets!
                Particle plume = alloc();
                plume.type = Sm64ParticlePacket.WATER_SPLASH;
                plume.x = plume.px = x;
                plume.y = plume.py = y + 0.55 * sc;
                plume.z = plume.pz = z;
                plume.vx = 0; plume.vy = 0.015; plume.vz = 0;
                plume.gravity = 0; plume.drag = 0.95;
                plume.startScale = 0.72f * sc;
                plume.endScale = 1.12f * sc;
                plume.aspectY = 1.9f;
                plume.age = 0;
                plume.maxAge = 11;
                plume.r = tr; plume.g = tg; plume.b = tb;
                plume.startAlpha = 0.96f;
                plume.loopAnim = false;

                int drops = Math.min(10, Math.max(3, clampedCount));
                for (int i = 0; i < drops; i++) {
                    double ang = RNG.nextDouble() * Math.PI * 2.0;
                    double spd = (0.06 + RNG.nextDouble() * 0.08) * Math.max(0.5f, spread);
                    Particle b = alloc();
                    b.type = Sm64ParticlePacket.WATER_BUBBLE;
                    b.x = b.px = x + Math.cos(ang) * 0.18;
                    b.y = b.py = y + 0.20;
                    b.z = b.pz = z + Math.sin(ang) * 0.18;
                    b.vx = Math.cos(ang) * spd;
                    b.vy = 0.11 + RNG.nextDouble() * 0.08;
                    b.vz = Math.sin(ang) * spd;
                    b.gravity = -0.016;
                    b.drag = 0.95;
                    b.startScale = 0.24f * sc;
                    b.endScale = 0.12f * sc;
                    b.aspectY = 1.0f;
                    b.age = 0;
                    b.maxAge = 12 + RNG.nextInt(6);
                    b.r = 235; b.g = 248; b.b = 255;
                    b.startAlpha = 0.90f;
                    b.loopAnim = false;
                }
            }
            case Sm64ParticlePacket.SPARKLE -> {
                for (int i = 0; i < clampedCount; i++) {
                    Particle p = alloc();
                    p.type = Sm64ParticlePacket.SPARKLE;
                    p.x = p.px = x + (RNG.nextDouble() - 0.5) * 2.0 * spread;
                    p.y = p.py = y + (RNG.nextDouble() - 0.35) * 1.4 * spread;
                    p.z = p.pz = z + (RNG.nextDouble() - 0.5) * 2.0 * spread;
                    p.vx = (RNG.nextDouble() - 0.5) * 0.045;
                    p.vy = 0.025 + RNG.nextDouble() * 0.045;
                    p.vz = (RNG.nextDouble() - 0.5) * 0.045;
                    p.gravity = -0.001;
                    p.drag = 0.94;
                    p.startScale = 0.34f * sc;
                    p.endScale = 0.44f * sc;
                    p.aspectY = 1.0f;
                    p.age = 0;
                    p.maxAge = 11 + RNG.nextInt(5);
                    p.r = tr; p.g = tg; p.b = tb;
                    p.startAlpha = 1.0f;
                    p.loopAnim = false;
                }
            }
            case Sm64ParticlePacket.FLAME -> {
                for (int i = 0; i < clampedCount; i++) {
                    Particle p = alloc();
                    p.type = Sm64ParticlePacket.FLAME;
                    p.x = p.px = x + (RNG.nextDouble() - 0.5) * spread;
                    p.y = p.py = y + (RNG.nextDouble() - 0.5) * spread * 0.5;
                    p.z = p.pz = z + (RNG.nextDouble() - 0.5) * spread;
                    p.vx = (RNG.nextDouble() - 0.5) * 0.028;
                    p.vy = 0.035 + RNG.nextDouble() * 0.04;
                    p.vz = (RNG.nextDouble() - 0.5) * 0.028;
                    p.gravity = 0.002;
                    p.drag = 0.92;
                    p.startScale = 0.36f * sc;
                    p.endScale = 0.14f * sc;
                    p.aspectY = 1.0f;
                    p.age = 0;
                    p.maxAge = 9 + RNG.nextInt(5);
                    // Fiery SM64 orange-yellow flame tint unless caller passed a custom tint
                    if (tintRgb == 0xFFFFFF) {
                        p.r = 255; p.g = 168; p.b = 36;
                    } else {
                        p.r = tr; p.g = tg; p.b = tb;
                    }
                    p.startAlpha = 0.96f;
                    p.loopAnim = true;
                }
            }
            case Sm64ParticlePacket.WATER_BUBBLE -> {
                for (int i = 0; i < clampedCount; i++) {
                    Particle p = alloc();
                    p.type = Sm64ParticlePacket.WATER_BUBBLE;
                    p.x = p.px = x + (RNG.nextDouble() - 0.5) * spread;
                    p.y = p.py = y + (RNG.nextDouble() - 0.5) * spread * 0.6;
                    p.z = p.pz = z + (RNG.nextDouble() - 0.5) * spread;
                    p.vx = (RNG.nextDouble() - 0.5) * 0.025;
                    p.vy = 0.04 + RNG.nextDouble() * 0.04;
                    p.vz = (RNG.nextDouble() - 0.5) * 0.025;
                    p.gravity = 0.002;
                    p.drag = 0.94;
                    p.startScale = 0.22f * sc;
                    p.endScale = 0.28f * sc;
                    p.aspectY = 1.0f;
                    p.age = 0;
                    p.maxAge = 14 + RNG.nextInt(8);
                    p.r = tr; p.g = tg; p.b = tb;
                    p.startAlpha = 0.86f;
                    p.loopAnim = false;
                }
            }
            default -> { // WALK_SMOKE
                for (int i = 0; i < clampedCount; i++) {
                    double ang = RNG.nextDouble() * Math.PI * 2.0;
                    double spd = (0.03 + RNG.nextDouble() * 0.05) * Math.max(0.4f, spread);
                    Particle p = alloc();
                    p.type = Sm64ParticlePacket.WALK_SMOKE;
                    p.x = p.px = x + (RNG.nextDouble() - 0.5) * spread * 0.8;
                    p.y = p.py = y + 0.12 + RNG.nextDouble() * 0.18;
                    p.z = p.pz = z + (RNG.nextDouble() - 0.5) * spread * 0.8;
                    p.vx = Math.cos(ang) * spd;
                    p.vy = 0.022 + RNG.nextDouble() * 0.035;
                    p.vz = Math.sin(ang) * spd;
                    p.gravity = 0.0;
                    p.drag = 0.88;
                    p.startScale = 0.36f * sc;
                    p.endScale = 0.68f * sc;
                    p.aspectY = 1.0f;
                    p.age = 0;
                    p.maxAge = 10 + RNG.nextInt(4);
                    p.r = tr; p.g = tg; p.b = tb;
                    p.startAlpha = 0.88f;
                    p.loopAnim = false;
                }
            }
        }
    }

    private static Particle alloc() {
        if (PARTICLES.size() >= MAX_PARTICLES) {
            return PARTICLES.remove(0);
        }
        Particle p = new Particle();
        PARTICLES.add(p);
        return p;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            if (!PARTICLES.isEmpty()) {
                PARTICLES.clear();
            }
            return;
        }
        if (mc.isPaused() || PARTICLES.isEmpty()) {
            return;
        }
        Iterator<Particle> it = PARTICLES.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.px = p.x;
            p.py = p.y;
            p.pz = p.z;
            p.x += p.vx;
            p.y += p.vy;
            p.z += p.vz;
            p.vx *= p.drag;
            p.vy = (p.vy + p.gravity) * p.drag;
            p.vz *= p.drag;
            p.age++;
            if (p.age >= p.maxAge) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || PARTICLES.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Sm64Dimension.isMushroomKingdom(mc.level)) {
            return;
        }
        Camera cam = event.getCamera();
        Vec3 camPos = cam.getPosition();
        Quaternionf camRot = cam.rotation();
        float pt = event.getPartialTick();

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();

        RenderSystem.depthMask(false);
        for (int i = 0; i < PARTICLES.size(); i++) {
            Particle p = PARTICLES.get(i);
            float t = Mth.clamp((p.age + pt) / (float) Math.max(1, p.maxAge), 0.0f, 1.0f);
            int frameCount = Sm64RomTextureLoader.getParticleFrameCount(p.type);
            int frame = p.loopAnim
                    ? ((p.age / 2) % Math.max(1, frameCount))
                    : Math.min(Math.max(0, frameCount - 1), (int) (t * frameCount));
            ResourceLocation tex = Sm64RomTextureLoader.getParticleFrame(p.type, frame);
            if (tex == null) {
                continue;
            }

            double ix = Mth.lerp(pt, p.px, p.x) - camPos.x;
            double iy = Mth.lerp(pt, p.py, p.y) - camPos.y;
            double iz = Mth.lerp(pt, p.pz, p.z) - camPos.z;

            float halfW = Mth.lerp(t, p.startScale, p.endScale) * 0.5f;
            float halfH = halfW * p.aspectY;
            float fade = (t > 0.72f) ? (1.0f - (t - 0.72f) / 0.28f) : 1.0f;
            int alpha = Mth.clamp((int) (255.0f * p.startAlpha * fade), 0, 255);
            if (alpha <= 4) {
                continue;
            }

            poseStack.pushPose();
            poseStack.translate(ix, iy, iz);
            poseStack.mulPose(camRot);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            Matrix4f pose = poseStack.last().pose();

            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(tex));
            emit(vc, pose, -halfW, -halfH, 0.0f, 1.0f, p.r, p.g, p.b, alpha);
            emit(vc, pose,  halfW, -halfH, 1.0f, 1.0f, p.r, p.g, p.b, alpha);
            emit(vc, pose,  halfW,  halfH, 1.0f, 0.0f, p.r, p.g, p.b, alpha);
            emit(vc, pose, -halfW,  halfH, 0.0f, 0.0f, p.r, p.g, p.b, alpha);
            poseStack.popPose();
        }
        buf.endBatch();
        RenderSystem.depthMask(true);
    }

    private static void emit(VertexConsumer vc, Matrix4f pose, float x, float y, float u, float v,
                             int r, int g, int b, int a) {
        vc.vertex(pose, x, y, 0.0f)
                .color(r, g, b, a)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0f, 1.0f, 0.0f)
                .endVertex();
    }
}
