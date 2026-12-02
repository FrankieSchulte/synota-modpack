package com.synota.oracle.entity;

import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.item.VerityOrbItem;
import com.synota.oracle.memory.VerityPlayerData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidType;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Physical 3D floating 50cm (~0.55 block) bright-yellow sphere companion entity ({@code synota_oracle:verity}).
 *
 * <p>Indestructible, zero-gravity, smooth shoulder-height hovering &amp; owner-facing tracking,
 * Shift+Right-Click pocketable into {@code synota_oracle:verity_orb}, and driven by live expression
 * and speech-talking state from server replies and client 50 Hz audio RMS.
 */
public final class VerityEntity extends PathfinderMob {
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(VerityEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> DATA_EXPRESSION =
            SynchedEntityData.defineId(VerityEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_STAYING =
            SynchedEntityData.defineId(VerityEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_TALKING =
            SynchedEntityData.defineId(VerityEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ANNOYED_TICKS =
            SynchedEntityData.defineId(VerityEntity.class, EntityDataSerializers.INT);

    private static final String[] VERITY_PUNCH_LINES = {
            "That was unnecessary.",
            "Please do not hit me.",
            "I am indestructible, which makes that mostly rude.",
            "I remember things like that, you know.",
            "My surface is solid, and my patience is finite."
    };

    private static final String[] FRIENDLY_PUNCH_LINES = {
            "Hey, careful! That tickles.",
            "Whoa, easy there — I am right here if you need something.",
            "Boop! If you want to tuck me away, Shift plus Right-Click works better."
    };

    private Vec3 stayAnchor = null;
    private int talkingTicksRemaining = 0;
    private int punchLineCursor = 0;

    public VerityEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = false;
        this.setPersistenceRequired();
        this.setInvulnerable(true);
    }

    /** Safe vanilla RangedAttribute maximum for MAX_HEALTH (Jade displays ∞ / ∞ via VerityJadePlugin). */
    public static final double MAX_HEALTH_VALUE = 1024.0;

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH_VALUE)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.FLYING_SPEED, 0.55)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_EXPRESSION, "happy");
        this.entityData.define(DATA_STAYING, false);
        this.entityData.define(DATA_TALKING, false);
        this.entityData.define(DATA_ANNOYED_TICKS, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FollowOwnerHoverGoal(this));
    }

    // -------------------------------------------------------------------------
    // Synced Companion State Accessors
    // -------------------------------------------------------------------------
    public Optional<UUID> getOwnerUuid() {
        return this.entityData.get(DATA_OWNER_UUID);
    }

    public void setOwnerUuid(UUID ownerUuid) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(ownerUuid));
    }

    public boolean isOwnedBy(Player player) {
        if (player == null) {
            return false;
        }
        Optional<UUID> owner = getOwnerUuid();
        return owner.isPresent() && owner.get().equals(player.getUUID());
    }

    public String getExpression() {
        String val = this.entityData.get(DATA_EXPRESSION);
        return (val == null || val.isBlank()) ? "happy" : val;
    }

    public void setExpression(String raw) {
        String norm = normalizeExpression(raw);
        this.entityData.set(DATA_EXPRESSION, norm);
    }

    public boolean isStaying() {
        return this.entityData.get(DATA_STAYING);
    }

    public void setStaying(boolean staying) {
        this.entityData.set(DATA_STAYING, staying);
        if (staying) {
            this.stayAnchor = this.position();
        } else {
            this.stayAnchor = null;
        }
    }

    public boolean isTalking() {
        return this.entityData.get(DATA_TALKING);
    }

    public void startTalking(int durationTicks) {
        this.talkingTicksRemaining = Math.max(20, Math.min(700, durationTicks));
        this.entityData.set(DATA_TALKING, true);
    }

    public void stopTalking() {
        this.talkingTicksRemaining = 0;
        this.entityData.set(DATA_TALKING, false);
    }

    public int getAnnoyedTicks() {
        return this.entityData.get(DATA_ANNOYED_TICKS);
    }

    public void triggerAnnoyed(int ticks) {
        this.entityData.set(DATA_ANNOYED_TICKS, Math.max(10, ticks));
    }

    // -------------------------------------------------------------------------
    // Tick, Indestructibility & Physics Safety
    // -------------------------------------------------------------------------
    @Override
    public void tick() {
        this.setNoGravity(true);
        super.tick();

        if (!this.level().isClientSide) {
            // Discard cleanly if replaced after an unloaded-chunk intra-dimension teleport (SM64 warps / Waystones)
            if (VerityCompanionManager.consumeIfSuperseded(this.getUUID())) {
                this.discard();
                return;
            }
            if (this.tickCount == 1 || this.tickCount % 40 == 0) {
                getOwnerUuid().ifPresent(ownerId -> VerityCompanionManager.trackLiveEntity(ownerId, this.getUUID()));
            }
            // Keep Verity permanently at max health (and upgrade pre-existing 20 HP entities) & unburnable
            AttributeInstance maxHealthAttr = this.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealthAttr != null && maxHealthAttr.getBaseValue() < MAX_HEALTH_VALUE) {
                maxHealthAttr.setBaseValue(MAX_HEALTH_VALUE);
            }
            if (this.getHealth() < this.getMaxHealth()) {
                this.setHealth(this.getMaxHealth());
            }
            if (this.isOnFire()) {
                this.clearFire();
            }
            if (this.talkingTicksRemaining > 0) {
                this.talkingTicksRemaining--;
                if (this.talkingTicksRemaining == 0) {
                    this.entityData.set(DATA_TALKING, false);
                }
            }
            int annoyed = getAnnoyedTicks();
            if (annoyed > 0) {
                this.entityData.set(DATA_ANNOYED_TICKS, annoyed - 1);
            }

            // Void rescue: never fall out of the world
            if (this.getY() < this.level().getMinBuildHeight() + 2) {
                ServerPlayer owner = findOnlineOwner();
                if (owner != null && owner.level() == this.level()) {
                    Vec3 safe = computeShoulderTarget(owner);
                    this.teleportTo(safe.x, safe.y, safe.z);
                    this.setDeltaMovement(Vec3.ZERO);
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof ServerPlayer sp) {
            // Soft visual reaction + annoyed expression, zero actual damage
            triggerAnnoyed(70);
            Vec3 away = this.position().subtract(sp.position());
            if (away.lengthSqr() > 0.001) {
                Vec3 nudge = away.normalize().scale(0.22);
                this.setDeltaMovement(nudge.x, 0.08, nudge.z);
            }
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.NEUTRAL, 0.35f, 0.85f);

            boolean karmaDipped = VerityPlayerData.recordPunch(sp);
            if (karmaDipped) {
                String[] lines = "friendly".equals(OracleConfig.resolvePersonalityMode())
                        ? FRIENDLY_PUNCH_LINES
                        : VERITY_PUNCH_LINES;
                String line = lines[punchLineCursor++ % lines.length];
                sp.sendSystemMessage(
                        Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                                .append(Component.literal(line).withStyle(ChatFormatting.WHITE))
                );
            }
        }
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
        // Floating companion never shoves players off ledges
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean canDrownInFluidType(FluidType type) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        // Floating entity never accumulates fall distance
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected float getStandingEyeHeight(net.minecraft.world.entity.Pose pose, net.minecraft.world.entity.EntityDimensions dims) {
        return dims.height * 0.5f;
    }

    // -------------------------------------------------------------------------
    // Player Interactions: Shift+Right-Click to Pocket, Right-Click Follow/Stay
    // -------------------------------------------------------------------------
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (this.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.PASS;
        }

        boolean isOwner = isOwnedBy(sp) || getOwnerUuid().isEmpty();
        if (!isOwner && !sp.hasPermissions(2)) {
            sp.sendSystemMessage(
                    Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                            .append(Component.literal("I belong to someone else.").withStyle(ChatFormatting.GRAY))
            );
            return InteractionResult.CONSUME;
        }

        if (getOwnerUuid().isEmpty()) {
            setOwnerUuid(sp.getUUID());
        }

        if (sp.isShiftKeyDown()) {
            ItemStack orb = VerityOrbItem.createFromEntity(this, sp);
            if (!sp.getInventory().add(orb)) {
                sp.drop(orb, false);
            }
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55f, 1.35f);
            VerityCompanionManager.unregisterEntity(sp.getUUID(), this.getUUID());
            this.discard();
            sp.sendSystemMessage(
                    Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                            .append(Component.literal("Tucked into your inventory as a Verity Orb. Right-click to release me.").withStyle(ChatFormatting.GRAY))
            );
            return InteractionResult.CONSUME;
        }

        boolean nowStaying = !isStaying();
        setStaying(nowStaying);
        VerityPlayerData.setStaying(sp, nowStaying);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.4f, nowStaying ? 0.95f : 1.2f);
        String msg = nowStaying
                ? "Staying right here. Shift+Right-Click to pocket me."
                : "Following you again.";
        sp.sendSystemMessage(
                Component.literal("[Verity] ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal(msg).withStyle(ChatFormatting.GRAY))
        );
        return InteractionResult.CONSUME;
    }

    // -------------------------------------------------------------------------
    // NBT Persistence
    // -------------------------------------------------------------------------
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        getOwnerUuid().ifPresent(uuid -> tag.putUUID("OwnerUUID", uuid));
        tag.putString("Expression", getExpression());
        tag.putBoolean("Staying", isStaying());
        if (stayAnchor != null) {
            tag.putDouble("StayX", stayAnchor.x);
            tag.putDouble("StayY", stayAnchor.y);
            tag.putDouble("StayZ", stayAnchor.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) {
            setOwnerUuid(tag.getUUID("OwnerUUID"));
        }
        if (tag.contains("Expression")) {
            setExpression(tag.getString("Expression"));
        }
        boolean staying = tag.getBoolean("Staying");
        this.entityData.set(DATA_STAYING, staying);
        if (staying && tag.contains("StayX")) {
            this.stayAnchor = new Vec3(tag.getDouble("StayX"), tag.getDouble("StayY"), tag.getDouble("StayZ"));
        }
    }

    // -------------------------------------------------------------------------
    // Helpers & Smooth Shoulder-Hover Follow Goal
    // -------------------------------------------------------------------------
    public ServerPlayer findOnlineOwner() {
        if (!(this.level() instanceof ServerLevel sl)) {
            return null;
        }
        Optional<UUID> owner = getOwnerUuid();
        if (owner.isEmpty() || sl.getServer() == null) {
            return null;
        }
        return sl.getServer().getPlayerList().getPlayer(owner.get());
    }

    public static Vec3 computeShoulderTarget(Player owner) {
        Vec3 eye = owner.getEyePosition();
        float yawRad = owner.getYRot() * ((float) Math.PI / 180.0f);
        // Horizontal forward & right vectors from player's facing yaw
        double fwdX = -Mth.sin(yawRad);
        double fwdZ = Mth.cos(yawRad);
        double rightX = -fwdZ;
        double rightZ = fwdX;
        return new Vec3(
                eye.x + rightX * 1.05 + fwdX * 0.25,
                eye.y + 0.12,
                eye.z + rightZ * 1.05 + fwdZ * 0.25
        );
    }

    public static String normalizeExpression(String raw) {
        if (raw == null) return "neutral";
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "happy" -> "happy";
            case "serious" -> "serious";
            case "curious", "thinking" -> "curious";
            case "annoyed" -> "annoyed";
            default -> "neutral";
        };
    }

    private void facePointSmoothly(Vec3 target) {
        Vec3 eye = this.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        if (horiz < 1.0e-4 && Math.abs(dy) < 1.0e-4) {
            return;
        }
        float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        float desiredPitch = (float) (-(Mth.atan2(dy, horiz) * (180.0 / Math.PI)));
        desiredPitch = Mth.clamp(desiredPitch, -40.0f, 40.0f);

        float nextYaw = Mth.approachDegrees(this.getYRot(), desiredYaw, 12.0f);
        float nextPitch = Mth.approachDegrees(this.getXRot(), desiredPitch, 9.0f);
        this.setYRot(nextYaw);
        this.yBodyRot = nextYaw;
        this.yHeadRot = nextYaw;
        this.setXRot(nextPitch);
    }

    private static final class FollowOwnerHoverGoal extends Goal {
        private final VerityEntity verity;

        FollowOwnerHoverGoal(VerityEntity verity) {
            this.verity = verity;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return true;
        }

        @Override
        public void tick() {
            ServerPlayer owner = verity.findOnlineOwner();
            double bob = Math.sin(verity.tickCount * 0.09) * 0.065;

            if (verity.isStaying()) {
                if (verity.stayAnchor == null) {
                    verity.stayAnchor = verity.position();
                }
                Vec3 desired = verity.stayAnchor.add(0.0, bob, 0.0);
                Vec3 delta = desired.subtract(verity.position());
                verity.setDeltaMovement(verity.getDeltaMovement().scale(0.6).add(delta.scale(0.18)));
                if (owner != null && owner.level() == verity.level() && owner.distanceToSqr(verity) <= 256.0) {
                    verity.facePointSmoothly(owner.getEyePosition());
                } else {
                    Player nearest = verity.level().getNearestPlayer(verity, 10.0);
                    if (nearest != null) {
                        verity.facePointSmoothly(nearest.getEyePosition());
                    }
                }
                return;
            }

            if (owner == null || owner.level() != verity.level() || owner.isSpectator()) {
                verity.setDeltaMovement(verity.getDeltaMovement().scale(0.75));
                return;
            }

            Vec3 desired = computeShoulderTarget(owner).add(0.0, bob, 0.0);
            double distSq = verity.position().distanceToSqr(desired);

            // Teleport smoothly beside owner if left far behind (> 24 blocks)
            if (distSq > 24.0 * 24.0) {
                verity.teleportTo(desired.x, desired.y, desired.z);
                verity.setDeltaMovement(Vec3.ZERO);
                verity.facePointSmoothly(owner.getEyePosition());
                return;
            }

            // Smooth spring-damped hover glide
            Vec3 toTarget = desired.subtract(verity.position());
            double dist = toTarget.length();
            if (dist > 0.12) {
                double speed = Mth.clamp(dist * 0.16, 0.04, 0.62);
                Vec3 desiredVel = toTarget.normalize().scale(speed);
                verity.setDeltaMovement(verity.getDeltaMovement().scale(0.58).add(desiredVel.scale(0.42)));
            } else {
                verity.setDeltaMovement(verity.getDeltaMovement().scale(0.65));
            }

            // Softly lift upward if bumping into a solid ceiling/wall while catching up
            if (verity.horizontalCollision && dist > 1.8) {
                Vec3 vel = verity.getDeltaMovement();
                verity.setDeltaMovement(vel.x, Math.max(vel.y, 0.22), vel.z);
            }

            verity.facePointSmoothly(owner.getEyePosition());
        }
    }
}
