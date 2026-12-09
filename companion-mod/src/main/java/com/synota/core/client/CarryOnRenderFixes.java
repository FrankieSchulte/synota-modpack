package com.synota.core.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.core.SynotaCore;
import com.synota.core.client.graphics.PhotonShaderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixes two Carry On rendering issues in Synota 2.0 (NeoForge 1.21.1):
 * <ol>
 *   <li><b>3rd-person carried mobs/blocks invisible under Iris/Photon shaders &amp; missing raised arms:</b>
 *       Carry On renders 3rd-person carried objects during {@code RenderLevelStageEvent.Stage.AFTER_PARTICLES}
 *       with depth testing disabled and a private glint-backed {@code BufferSource}, which runs <em>after</em>
 *       Iris executes Photon's deferred lighting pass ({@code beginTranslucents}). Moving 3rd-person rendering to
 *       {@code Stage.AFTER_ENTITIES} with depth testing enabled, Minecraft's shared {@code renderBuffers().bufferSource()},
 *       proper world-position syncing on the carried entity, perspective-invariant hand placement, and vanilla arm-pose
 *       fallback while carrying makes carried mobs &amp; blocks render cleanly in the player's hands under both shaders
 *       and vanilla rendering.</li>
 *   <li><b>1st-person carried mobs blocking the screen (e.g. Hybrid Aquatic Hermit Crab):</b>
 *       Carry On uses a fixed {@code 0.8} scale and {@code translate(0, -bbHeight - 0.1, bbWidth + 0.1)}, which pulls
 *       short-hitbox mobs with tall visual models/shells (like Hermit Crab at {@code 0.5x0.3} with an equipped shell
 *       extending up to ~0.95 blocks tall) straight into the camera near plane and dead center over the crosshair.
 *       Computing safe visual bounds and framing every mob with a guaranteed minimum front clearance and below-crosshair
 *       top margin keeps carried mobs clearly visible in hand view without ever obstructing the player's screen.</li>
 * </ol>
 */
public final class CarryOnRenderFixes {
    // 1st-person framing constants (hand camera uses 70 deg vertical FOV -> tan(35 deg) ~= 0.700)
    static final float FP_MIN_SCALE = 0.32F;
    static final float FP_MAX_SCALE = 0.75F;
    static final float FP_TARGET_SCALED_EXTENT = 0.80F;
    static final float FP_MIN_CENTER_DISTANCE = 0.95F;
    static final float FP_MIN_FRONT_CLEARANCE = 0.72F;
    static final float FP_FRONT_DEPTH_FACTOR = 0.55F;
    static final float FP_TOP_BELOW_CROSSHAIR_RATIO = 0.16F;

    private static final float MIN_RAW_DIM = 0.25F;
    private static final float MAX_CULL_BOX_DIM = 6.0F;
    private static final float MIN_VISUAL_HEIGHT_FLOOR = 0.55F;
    private static final float MIN_VISUAL_HEIGHT_PER_WIDTH = 0.85F;
    private static final float SHELLED_MIN_WIDTH = 0.85F;
    private static final float SHELLED_MIN_HEIGHT = 0.95F;

    private static final Set<String> LOGGED_RENDER_ERRORS = ConcurrentHashMap.newKeySet();

    private static volatile boolean carryOnReflectionChecked = false;
    private static volatile boolean carryOnAvailable = false;
    private static Method getCarryDataMethod;
    private static Method isCarryingAnyMethod;
    private static Method isCarryingTypeMethod;
    private static Method getActiveScriptMethod;
    private static Object carryTypeBlock;
    private static Object carryTypeEntity;
    private static Method getRenderStateMethod;
    private static Method getRenderBlockMethod;
    private static Method getRenderEntityMethod;
    private static Method getRenderHeightMethod;
    private static Method getExactPosMethod;
    private static Method getExactBodyRotationDegreesMethod;
    private static Method doSneakCheckMethod;
    private static Method isChestMethod;
    private static Method performScriptTransformationMethod;
    private static Method renderBakedModelMethod;
    private static Method getPlayerScaleFactorMethod;
    private static Method realCameraIsRenderingMethod;
    private static Object clientConfigObject;
    private static Field facePlayerField;
    private static boolean firstPersonModLoaded;

    private static volatile boolean hybridAquaticChecked = false;
    private static Class<?> baseWaterAnimalClass;
    private static Method waterAnimalGetSizeMethod;
    private static Class<?> baseCrustaceanClass;
    private static Method crustaceanGetShellItemMethod;

    private static volatile boolean epicFightPatchChecked = false;
    private static Method entityPatchGetOriginalMethod;

    private CarryOnRenderFixes() {}

    /** Estimated rendered width and height of a carried mob in entity-local block units. */
    public record VisualBounds(float width, float height) {}

    /** Camera-relative first-person entity transform applied after {@code Axis.YP.rotationDegrees(180)}. */
    public record FirstPersonTransform(float scale, float translateY, float translateZ) {
        public float centerDistance() {
            return scale * translateZ;
        }

        public float frontDistance(VisualBounds bounds) {
            return scale * (translateZ - bounds.width() * FP_FRONT_DEPTH_FACTOR);
        }

        public float topViewRatio(VisualBounds bounds) {
            float d = centerDistance();
            return d > 1e-4F ? (scale * (translateY + bounds.height())) / d : 0.0F;
        }

        public float midViewRatio(VisualBounds bounds) {
            float d = centerDistance();
            return d > 1e-4F ? (scale * (translateY + bounds.height() * 0.5F)) / d : 0.0F;
        }
    }

    /** Perspective-invariant third-person entity placement relative to the player's feet and body yaw. */
    public record ThirdPersonEntityTransform(
            float scale,
            float preScaleYOffset,
            float localYOffset,
            float localZOffset
    ) {}

    /**
     * Estimates conservative rendered bounds for a mob given its hitbox dimensions, optional dynamic
     * model scale (such as Hybrid Aquatic's variable-size water animals), and whether it has a tall
     * shell/back attachment that exceeds its collision box.
     */
    public static VisualBounds estimateVisualBounds(
            float rawWidth,
            float rawHeight,
            float extraModelScale,
            boolean hasShellOrOversizedBack
    ) {
        float safeScale = Mth.clamp(Float.isFinite(extraModelScale) ? extraModelScale : 1.0F, 0.5F, 2.5F);
        float w = Math.max(MIN_RAW_DIM, Float.isFinite(rawWidth) ? rawWidth : 0.5F) * safeScale;
        float h = Math.max(MIN_RAW_DIM, Float.isFinite(rawHeight) ? rawHeight : 0.5F) * safeScale;

        // Many short critters (crabs, turtles, spiders, snails) have flat collision boxes whose
        // actual 3D geometry rises well above bbHeight.
        float minVisualHeight = Math.max(MIN_VISUAL_HEIGHT_FLOOR, w * MIN_VISUAL_HEIGHT_PER_WIDTH);
        h = Math.max(h, minVisualHeight);

        if (hasShellOrOversizedBack) {
            w = Math.max(w, SHELLED_MIN_WIDTH * safeScale);
            h = Math.max(h, SHELLED_MIN_HEIGHT * safeScale);
        }
        return new VisualBounds(w, h);
    }

    /**
     * Computes a screen-safe first-person transform for a carried entity so it stays clearly visible
     * in the lower viewport without ever clipping the near plane or obstructing the crosshair.
     */
    public static FirstPersonTransform computeFirstPersonEntityTransform(VisualBounds bounds) {
        float w = Math.max(MIN_RAW_DIM, bounds.width());
        float h = Math.max(MIN_RAW_DIM, bounds.height());
        float maxDim = Math.max(w, h);

        float scale = Mth.clamp(FP_TARGET_SCALED_EXTENT / Math.max(1.0F, maxDim), FP_MIN_SCALE, FP_MAX_SCALE);
        float scaledWidth = scale * w;
        float scaledHeight = scale * h;

        float centerDistance = Math.max(
                FP_MIN_CENTER_DISTANCE,
                FP_MIN_FRONT_CLEARANCE + scaledWidth * FP_FRONT_DEPTH_FACTOR
        );
        float camTopY = -FP_TOP_BELOW_CROSSHAIR_RATIO * centerDistance;
        float camFeetY = camTopY - scaledHeight;

        return new FirstPersonTransform(scale, camFeetY / scale, centerDistance / scale);
    }

    /**
     * Computes a perspective-invariant third-person transform placing a carried entity cleanly in
     * front of the player's outstretched arms regardless of camera mode (1st-person watching a friend,
     * 3rd-person back, or 3rd-person front).
     */
    public static ThirdPersonEntityTransform computeThirdPersonEntityTransform(
            float rawWidth,
            float rawHeight,
            float playerScaleFactor,
            boolean sneaking,
            boolean horizontalPose
    ) {
        float w = Math.max(MIN_RAW_DIM, Float.isFinite(rawWidth) ? rawWidth : 0.6F);
        float h = Math.max(MIN_RAW_DIM, Float.isFinite(rawHeight) ? rawHeight : 0.6F);
        float safeInvScale = Math.max(0.001F, Float.isFinite(playerScaleFactor) ? playerScaleFactor : 1.0F);
        float playerScale = 1.0F / safeInvScale;

        float area = Math.min(9.9F, h * w);
        float entityScale = Mth.clamp((10.0F - area) * 0.08F, 0.35F, 0.78F);

        float baseZ = Math.max(0.70F, w - 0.10F);
        float preScaleY = sneaking ? -0.24F * playerScale : 0.0F;
        float localY = horizontalPose
                ? playerScale
                : playerScale + (h * 0.5F) * (playerScale - 1.0F);
        float localZ = horizontalPose
                ? baseZ * playerScale
                : baseZ * playerScale - (w * 0.5F) * (playerScale - 1.0F);

        return new ThirdPersonEntityTransform(entityScale, preScaleY, localY, localZ);
    }

    /**
     * Returns {@code true} if the given player is currently carrying anything with Carry On.
     * Used by {@code EpicFightCarryOnArmsMixin} to let vanilla {@code PlayerRenderer} + Carry On's
     * {@code HumanoidModelMixin} raise both arms naturally while carrying.
     */
    public static boolean isPlayerCarrying(Player player) {
        if (player == null || !ensureCarryOnReflection()) {
            return false;
        }
        try {
            Object carryData = getCarryDataMethod.invoke(null, player);
            return carryData != null && Boolean.TRUE.equals(isCarryingAnyMethod.invoke(carryData));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Resolves an Epic Fight {@code AbstractClientPlayerPatch} instance to its underlying
     * {@link Player} and checks whether that player is actively carrying with Carry On.
     */
    public static boolean isEntityPatchCarrying(Object playerPatch) {
        if (playerPatch == null || !ensureCarryOnReflection()) {
            return false;
        }
        try {
            if (!epicFightPatchChecked) {
                epicFightPatchChecked = true;
                try {
                    Class<?> patchCls = Class.forName("yesman.epicfight.world.capabilities.entitypatch.EntityPatch");
                    entityPatchGetOriginalMethod = patchCls.getMethod("getOriginal");
                } catch (Throwable ignored) {
                    entityPatchGetOriginalMethod = null;
                }
            }
            Method getOriginal = entityPatchGetOriginalMethod;
            if (getOriginal == null) {
                return false;
            }
            Object orig = getOriginal.invoke(playerPatch);
            return orig instanceof Player player && isPlayerCarrying(player);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Safe, screen-aware replacement for {@code CarriedObjectRender.drawFirstPersonEntity}.
     */
    public static void renderFirstPersonEntity(
            Player player,
            MultiBufferSource buffer,
            PoseStack poseStack,
            int light,
            float partialTicks
    ) {
        if (player == null || buffer == null || poseStack == null || !ensureCarryOnReflection()) {
            return;
        }
        try {
            Object carryData = getCarryDataMethod.invoke(null, player);
            if (carryData == null) {
                return;
            }
            Entity entity = (Entity) getRenderEntityMethod.invoke(null, player);
            if (entity == null) {
                return;
            }

            Vec3 exactPos = (Vec3) getExactPosMethod.invoke(null, player, partialTicks);
            prepareCarriedEntity(entity, exactPos);

            VisualBounds bounds = resolveVisualBounds(entity);
            FirstPersonTransform fp = computeFirstPersonEntityTransform(bounds);

            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            poseStack.pushPose();
            dispatcher.setRenderShadow(false);
            try {
                poseStack.scale(fp.scale(), fp.scale(), fp.scale());
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                poseStack.translate(0.0, fp.translateY(), fp.translateZ());

                applyActiveScriptIfPresent(carryData, poseStack);

                dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0F, 0.0F, poseStack, buffer, light);
            } catch (Throwable t) {
                logRenderErrorOnce("first_person", entity, t);
            } finally {
                dispatcher.setRenderShadow(true);
                poseStack.popPose();
            }
        } catch (Throwable t) {
            logRenderErrorOnce("first_person_setup", null, t);
        }
    }

    /**
     * Clean, shader-compatible 3rd-person Carry On renderer executed at
     * {@link RenderLevelStageEvent.Stage#AFTER_ENTITIES} (before Iris's deferred lighting /
     * {@code beginTranslucents} pass) with depth testing enabled and Minecraft's shared
     * {@code renderBuffers().bufferSource()}.
     */
    public static void renderThirdPerson(RenderLevelStageEvent event) {
        if (event == null || PhotonShaderState.isIrisShadowPassActive() || !ensureCarryOnReflection()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }

        boolean isFirstPerson = mc.options.getCameraType().isFirstPerson();
        boolean allowLocalFirstPerson = firstPersonModLoaded || isRealCameraRendering();

        // Fast-path scan: avoid touching PoseStack or RenderBuffers when nobody is carrying.
        boolean anyCarrying = false;
        for (Player player : level.players()) {
            if (isFirstPerson && player == mc.player && !allowLocalFirstPerson) {
                continue;
            }
            if (isCarryingBlockOrEntity(player)) {
                anyCarrying = true;
                break;
            }
        }
        if (!anyCarrying) {
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();

        PoseStack poseStack = new PoseStack();
        poseStack.mulPose(event.getPoseStack().last().pose());

        boolean renderedAny = false;
        for (Player player : level.players()) {
            if (isFirstPerson && player == mc.player && !allowLocalFirstPerson) {
                continue;
            }
            try {
                Object carryData = getCarryDataMethod.invoke(null, player);
                if (carryData == null) {
                    continue;
                }
                boolean carryingBlock = Boolean.TRUE.equals(isCarryingTypeMethod.invoke(carryData, carryTypeBlock));
                boolean carryingEntity = !carryingBlock
                        && Boolean.TRUE.equals(isCarryingTypeMethod.invoke(carryData, carryTypeEntity));
                if (!carryingBlock && !carryingEntity) {
                    continue;
                }

                int light = dispatcher.getPackedLightCoords(player, partialTick);
                Vec3 playerPos = (Vec3) getExactPosMethod.invoke(null, player, partialTick);
                float bodyRotDeg = (Float) getExactBodyRotationDegreesMethod.invoke(null, player, partialTick);
                float playerScaleFactor = (Float) getPlayerScaleFactorMethod.invoke(null, player);
                boolean sneaking = Boolean.TRUE.equals(doSneakCheckMethod.invoke(null, player));

                if (carryingBlock) {
                    renderThirdPersonBlock(
                            player,
                            carryData,
                            partialTick,
                            playerPos,
                            cameraPos,
                            bodyRotDeg,
                            playerScaleFactor,
                            sneaking,
                            poseStack,
                            bufferSource,
                            light
                    );
                    renderedAny = true;
                } else {
                    if (renderThirdPersonEntity(
                            player,
                            carryData,
                            partialTick,
                            playerPos,
                            cameraPos,
                            bodyRotDeg,
                            playerScaleFactor,
                            sneaking,
                            poseStack,
                            bufferSource,
                            dispatcher,
                            light
                    )) {
                        renderedAny = true;
                    }
                }
            } catch (Throwable t) {
                logRenderErrorOnce("third_person_player", player, t);
            }
        }

        if (renderedAny) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            // Mirrors LevelRenderer's own entity flush right before AFTER_ENTITIES:
            // under Iris FullyBufferedMultiBufferSource these defer cleanly until before beginTranslucents();
            // without Iris they flush carried entities & blocks immediately with active depth testing.
            bufferSource.endLastBatch();
            bufferSource.endBatch(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
            bufferSource.endBatch(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
            bufferSource.endBatch(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
            bufferSource.endBatch(RenderType.entitySmoothCutout(InventoryMenu.BLOCK_ATLAS));
        }
    }

    private static boolean renderThirdPersonEntity(
            Player player,
            Object carryData,
            float partialTick,
            Vec3 playerPos,
            Vec3 cameraPos,
            float bodyRotDeg,
            float playerScaleFactor,
            boolean sneaking,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            EntityRenderDispatcher dispatcher,
            int light
    ) throws Exception {
        Entity entity = (Entity) getRenderEntityMethod.invoke(null, player);
        if (entity == null) {
            return false;
        }

        prepareCarriedEntity(entity, playerPos);

        EntityDimensions dims = resolveEntityDimensions(entity);
        Pose pose = player.getPose();
        boolean swimming = pose == Pose.SWIMMING;
        boolean fallFlying = pose == Pose.FALL_FLYING;
        boolean horizontalPose = swimming || fallFlying;

        ThirdPersonEntityTransform tp = computeThirdPersonEntityTransform(
                dims.width(),
                dims.height(),
                playerScaleFactor,
                sneaking,
                horizontalPose
        );

        poseStack.pushPose();
        dispatcher.setRenderShadow(false);
        try {
            poseStack.translate(
                    playerPos.x - cameraPos.x,
                    playerPos.y - cameraPos.y,
                    playerPos.z - cameraPos.z
            );
            poseStack.mulPose(Axis.YP.rotationDegrees(bodyRotDeg));

            if (tp.preScaleYOffset() != 0.0F) {
                poseStack.translate(0.0, tp.preScaleYOffset(), 0.0);
            }

            if (swimming) {
                applySwimmingEntityTilt(player, partialTick, playerScaleFactor, poseStack);
            } else if (fallFlying) {
                applyFallFlyingEntityTilt(player, partialTick, playerScaleFactor, poseStack);
            }

            poseStack.scale(tp.scale(), tp.scale(), tp.scale());
            poseStack.translate(0.0, tp.localYOffset(), tp.localZOffset());

            if (horizontalPose) {
                poseStack.mulPose(Axis.XN.rotationDegrees(90.0F));
                poseStack.translate(0.0, -0.2 * dims.height(), 0.0);
                if (fallFlying) {
                    poseStack.translate(0.0, 0.0, 0.2);
                }
            }

            applyActiveScriptIfPresent(carryData, poseStack);

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0F, 0.0F, poseStack, bufferSource, light);
            return true;
        } catch (Throwable t) {
            logRenderErrorOnce("third_person_entity", entity, t);
            return false;
        } finally {
            dispatcher.setRenderShadow(true);
            poseStack.popPose();
        }
    }

    private static void renderThirdPersonBlock(
            Player player,
            Object carryData,
            float partialTick,
            Vec3 playerPos,
            Vec3 cameraPos,
            float bodyRotDeg,
            float playerScaleFactor,
            boolean sneaking,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int light
    ) throws Exception {
        BlockState state = (BlockState) getRenderStateMethod.invoke(null, player);
        if (state == null) {
            return;
        }
        Block block = state.getBlock();
        ItemStack stack = new ItemStack(block.asItem());
        BakedModel bakedModel = (BakedModel) getRenderBlockMethod.invoke(null, player);
        float renderHeight = (Float) getRenderHeightMethod.invoke(null, player);
        boolean facePlayer = isFacePlayerEnabled();
        boolean chest = Boolean.TRUE.equals(isChestMethod.invoke(null, block));
        float safeInvScale = Math.max(0.001F, playerScaleFactor);
        float playerScale = 1.0F / safeInvScale;
        Pose pose = player.getPose();

        poseStack.pushPose();
        try {
            poseStack.translate(
                    playerPos.x - cameraPos.x,
                    playerPos.y - cameraPos.y,
                    playerPos.z - cameraPos.z
            );
            poseStack.mulPose(Axis.YP.rotationDegrees(bodyRotDeg));
            poseStack.scale(0.6F, 0.6F, 0.6F);

            if (sneaking) {
                poseStack.translate(0.0, -0.4 * playerScale, 0.0);
            }
            if (pose == Pose.SWIMMING) {
                float swimAmount = player.getSwimAmount(partialTick);
                float pitch = player.isInWater() ? -90.0F - player.xRotO : -90.0F;
                float tilt = Mth.lerp(swimAmount, 0.0F, pitch);
                poseStack.mulPose(Axis.XN.rotationDegrees(tilt));
                poseStack.translate(0.0, -1.5 * playerScale, -1.848 * playerScale);
            } else if (pose == Pose.FALL_FLYING) {
                applyFallFlyingBlockTilt(player, partialTick, playerScale, poseStack);
            }

            poseStack.translate(0.0, 1.6 * playerScale, 0.65 * playerScale);
            if (facePlayer != chest) {
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            float heightOffset = (renderHeight - 1.0F) / 1.2F;
            poseStack.translate(0.0F, -heightOffset * playerScale, 0.0F);

            applyActiveScriptIfPresent(carryData, poseStack);

            RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            renderBakedModelMethod.invoke(null, stack, poseStack, bufferSource, light, bakedModel);
        } catch (Throwable t) {
            logRenderErrorOnce("third_person_block", player, t);
        } finally {
            poseStack.popPose();
        }
    }

    private static void applySwimmingEntityTilt(
            Player player,
            float partialTick,
            float playerScaleFactor,
            PoseStack poseStack
    ) {
        float playerScale = 1.0F / Math.max(0.001F, playerScaleFactor);
        float swimAmount = player.getSwimAmount(partialTick);
        float pitch = player.isInWater() ? -90.0F - player.xRotO : -90.0F;
        float tilt = Mth.lerp(swimAmount, 0.0F, pitch);
        poseStack.mulPose(Axis.XN.rotationDegrees(tilt));
        poseStack.translate(0.0, -0.9 * playerScale, -1.11 * playerScale);
    }

    private static void applyFallFlyingEntityTilt(
            Player player,
            float partialTick,
            float playerScaleFactor,
            PoseStack poseStack
    ) {
        float playerScale = 1.0F / Math.max(0.001F, playerScaleFactor);
        float flyTicks = player.getFallFlyingTicks() + partialTick;
        float progress = Mth.clamp(flyTicks * flyTicks / 100.0F, 0.0F, 1.0F);
        if (!player.isAutoSpinAttack()) {
            poseStack.mulPose(Axis.XN.rotationDegrees(progress * (-90.0F - player.xRotO)));
        }
        poseStack.translate(0.0, -0.12 * playerScale, -0.81 * playerScale);
    }

    private static void applyFallFlyingBlockTilt(
            Player player,
            float partialTick,
            float playerScale,
            PoseStack poseStack
    ) {
        float flyTicks = player.getFallFlyingTicks() + partialTick;
        float progress = Mth.clamp(flyTicks * flyTicks / 100.0F, 0.0F, 1.0F);
        if (!player.isAutoSpinAttack()) {
            poseStack.mulPose(Axis.XN.rotationDegrees(progress * (-90.0F - player.xRotO)));
        }
        poseStack.translate(0.0, -0.2 * playerScale, -1.35 * playerScale);
    }

    private static void prepareCarriedEntity(Entity entity, Vec3 playerPos) {
        if (playerPos != null) {
            entity.setPos(playerPos.x, playerPos.y, playerPos.z);
            entity.xo = playerPos.x;
            entity.yo = playerPos.y;
            entity.zo = playerPos.z;
            entity.xOld = playerPos.x;
            entity.yOld = playerPos.y;
            entity.zOld = playerPos.z;
        }
        entity.setYRot(0.0F);
        entity.yRotO = 0.0F;
        entity.setXRot(0.0F);
        entity.xRotO = 0.0F;
        entity.setYHeadRot(0.0F);
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = 0.0F;
            living.yBodyRotO = 0.0F;
            living.yHeadRot = 0.0F;
            living.yHeadRotO = 0.0F;
            living.hurtTime = 0;
        }
    }

    private static EntityDimensions resolveEntityDimensions(Entity entity) {
        if (entity.tickCount == 0) {
            EntityDimensions dims = entity.getDimensions(entity.getPose());
            if (dims != null && dims.width() > 0.0F && dims.height() > 0.0F) {
                return dims;
            }
        }
        float w = entity.getBbWidth();
        float h = entity.getBbHeight();
        if (w <= 0.0F || h <= 0.0F) {
            EntityDimensions dims = entity.getDimensions(entity.getPose());
            if (dims != null) {
                return dims;
            }
        }
        return EntityDimensions.fixed(Math.max(MIN_RAW_DIM, w), Math.max(MIN_RAW_DIM, h));
    }

    private static VisualBounds resolveVisualBounds(Entity entity) {
        EntityDimensions dims = resolveEntityDimensions(entity);
        float rawWidth = dims.width();
        float rawHeight = dims.height();

        // Respect custom visual culling boxes when a modded mob reports larger render bounds
        try {
            AABB cullBox = entity.getBoundingBoxForCulling();
            if (cullBox != null) {
                double cw = Math.max(cullBox.getXsize(), cullBox.getZsize());
                double ch = cullBox.getYsize();
                if (Double.isFinite(cw) && cw > rawWidth && cw <= MAX_CULL_BOX_DIM) {
                    rawWidth = (float) cw;
                }
                if (Double.isFinite(ch) && ch > rawHeight && ch <= MAX_CULL_BOX_DIM) {
                    rawHeight = (float) ch;
                }
            }
        } catch (Throwable ignored) {
        }

        float extraModelScale = 1.0F;
        boolean hasShellOrOversizedBack = false;

        // Detect Hybrid Aquatic variable-size water animals & shelled crustaceans (e.g. Hermit Crab)
        ensureHybridAquaticReflection();
        if (baseWaterAnimalClass != null && baseWaterAnimalClass.isInstance(entity) && waterAnimalGetSizeMethod != null) {
            try {
                Object sizeObj = waterAnimalGetSizeMethod.invoke(entity);
                if (sizeObj instanceof Number n) {
                    extraModelScale = Mth.clamp(1.0F + n.intValue() * 0.05F, 0.75F, 1.50F);
                }
            } catch (Throwable ignored) {
            }
        }
        if (baseCrustaceanClass != null && baseCrustaceanClass.isInstance(entity)) {
            hasShellOrOversizedBack = true;
            if (crustaceanGetShellItemMethod != null) {
                try {
                    Object shell = crustaceanGetShellItemMethod.invoke(entity);
                    if (shell instanceof ItemStack stack && !stack.isEmpty()) {
                        hasShellOrOversizedBack = true;
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (key != null) {
            String path = key.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("hermit_crab")
                    || path.contains("nautilus")
                    || path.contains("snail")
                    || path.contains("turtle")) {
                hasShellOrOversizedBack = true;
            }
        }

        return estimateVisualBounds(rawWidth, rawHeight, extraModelScale, hasShellOrOversizedBack);
    }

    private static boolean isCarryingBlockOrEntity(Player player) {
        try {
            Object carryData = getCarryDataMethod.invoke(null, player);
            if (carryData == null) {
                return false;
            }
            return Boolean.TRUE.equals(isCarryingTypeMethod.invoke(carryData, carryTypeBlock))
                    || Boolean.TRUE.equals(isCarryingTypeMethod.invoke(carryData, carryTypeEntity));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void applyActiveScriptIfPresent(Object carryData, PoseStack poseStack) {
        try {
            Object optObj = getActiveScriptMethod.invoke(carryData);
            if (optObj instanceof Optional<?> opt && opt.isPresent()) {
                performScriptTransformationMethod.invoke(null, poseStack, opt.get());
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isRealCameraRendering() {
        Method m = realCameraIsRenderingMethod;
        if (m == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(m.invoke(null));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isFacePlayerEnabled() {
        try {
            return clientConfigObject != null && facePlayerField != null && facePlayerField.getBoolean(clientConfigObject);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean ensureCarryOnReflection() {
        if (carryOnReflectionChecked) {
            return carryOnAvailable;
        }
        carryOnReflectionChecked = true;
        try {
            ModList mods = ModList.get();
            if (mods != null) {
                if (!mods.isLoaded("carryon")) {
                    carryOnAvailable = false;
                    return false;
                }
                firstPersonModLoaded = mods.isLoaded("firstperson") || mods.isLoaded("firstpersonmod");
            }

            Class<?> dataMgrCls = Class.forName("tschipp.carryon.common.carry.CarryOnDataManager");
            Class<?> dataCls = Class.forName("tschipp.carryon.common.carry.CarryOnData");
            Class<?> carryTypeCls = Class.forName("tschipp.carryon.common.carry.CarryOnData$CarryType");
            Class<?> scriptCls = Class.forName("tschipp.carryon.common.scripting.CarryOnScript");
            Class<?> helperCls = Class.forName("tschipp.carryon.client.render.CarryRenderHelper");
            Class<?> sizeHelperCls = Class.forName("tschipp.carryon.utils.SizeHelper");
            Class<?> constantsCls = Class.forName("tschipp.carryon.Constants");

            getCarryDataMethod = dataMgrCls.getMethod("getCarryData", Player.class);
            isCarryingAnyMethod = dataCls.getMethod("isCarrying");
            isCarryingTypeMethod = dataCls.getMethod("isCarrying", carryTypeCls);
            getActiveScriptMethod = dataCls.getMethod("getActiveScript");

            carryTypeBlock = carryTypeCls.getField("BLOCK").get(null);
            carryTypeEntity = carryTypeCls.getField("ENTITY").get(null);

            getRenderStateMethod = helperCls.getMethod("getRenderState", Player.class);
            getRenderBlockMethod = helperCls.getMethod("getRenderBlock", Player.class);
            getRenderEntityMethod = helperCls.getMethod("getRenderEntity", Player.class);
            getRenderHeightMethod = helperCls.getMethod("getRenderHeight", Player.class);
            getExactPosMethod = helperCls.getMethod("getExactPos", Entity.class, float.class);
            getExactBodyRotationDegreesMethod = helperCls.getMethod("getExactBodyRotationDegrees", LivingEntity.class, float.class);
            doSneakCheckMethod = helperCls.getMethod("doSneakCheck", Player.class);
            isChestMethod = helperCls.getMethod("isChest", Block.class);
            performScriptTransformationMethod = helperCls.getMethod("performScriptTransformation", PoseStack.class, scriptCls);
            renderBakedModelMethod = helperCls.getMethod(
                    "renderBakedModel",
                    ItemStack.class,
                    PoseStack.class,
                    MultiBufferSource.class,
                    int.class,
                    BakedModel.class
            );
            getPlayerScaleFactorMethod = sizeHelperCls.getMethod("getPlayerScaleFactor", Player.class);

            try {
                Class<?> realCameraCls = Class.forName("tschipp.carryon.client.compat.RealCameraCompat");
                realCameraIsRenderingMethod = realCameraCls.getMethod("isRendering");
            } catch (Throwable ignored) {
                realCameraIsRenderingMethod = null;
            }

            try {
                Field clientCfgField = constantsCls.getField("CLIENT_CONFIG");
                clientConfigObject = clientCfgField.get(null);
                if (clientConfigObject != null) {
                    facePlayerField = clientConfigObject.getClass().getField("facePlayer");
                }
            } catch (Throwable ignored) {
                clientConfigObject = null;
                facePlayerField = null;
            }

            carryOnAvailable = true;
        } catch (Throwable t) {
            SynotaCore.LOGGER.warn("[Synota] Carry On reflection init failed; Carry On render fixes disabled: {}", t.toString());
            carryOnAvailable = false;
        }
        return carryOnAvailable;
    }

    private static void ensureHybridAquaticReflection() {
        if (hybridAquaticChecked) {
            return;
        }
        hybridAquaticChecked = true;
        try {
            baseWaterAnimalClass = Class.forName("dev.hybridlabs.hapi.entity.base.aquatic.BaseWaterAnimal");
            waterAnimalGetSizeMethod = baseWaterAnimalClass.getMethod("getSize");
        } catch (Throwable ignored) {
            baseWaterAnimalClass = null;
            waterAnimalGetSizeMethod = null;
        }
        try {
            baseCrustaceanClass = Class.forName("dev.hybridlabs.hapi.entity.base.aquatic.BaseCrustaceanEntity");
            crustaceanGetShellItemMethod = baseCrustaceanClass.getMethod("getShellItem");
        } catch (Throwable ignored) {
            baseCrustaceanClass = null;
            crustaceanGetShellItemMethod = null;
        }
    }

    private static void logRenderErrorOnce(String stage, Entity entity, Throwable t) {
        String id = entity != null ? String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())) : "none";
        String key = stage + ":" + id + ":" + t.getClass().getSimpleName();
        if (LOGGED_RENDER_ERRORS.add(key)) {
            SynotaCore.LOGGER.warn("[Synota] Carry On render error ({} / {}): {}", stage, id, t.toString());
        }
    }
}
