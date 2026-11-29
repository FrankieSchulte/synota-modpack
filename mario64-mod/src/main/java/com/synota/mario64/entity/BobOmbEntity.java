package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64ServerCollision;
import com.synota.mario64.network.Sm64HealthPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Wind-up walking Bob-omb with spinning golden back key!
 * Lights its fuse when spotting a player, chases rapidly while flashing, can be grabbed & thrown
 * with Left-Click ([B]) just like 1996 SM64, and explodes WITHOUT breaking any blocks!
 */
public class BobOmbEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_LIT =
            SynchedEntityData.defineId(BobOmbEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FUSE =
            SynchedEntityData.defineId(BobOmbEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HOLDER_ID =
            SynchedEntityData.defineId(BobOmbEntity.class, EntityDataSerializers.INT);

    private static final int MAX_FUSE_TICKS = 70;
    private boolean airborneThrown = false;
    private int thrownTicks = 0;

    public BobOmbEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 11.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_LIT, false);
        this.entityData.define(DATA_FUSE, MAX_FUSE_TICKS);
        this.entityData.define(DATA_HOLDER_ID, -1);
    }

    public boolean isLit() {
        return this.entityData.get(DATA_LIT);
    }

    public int getFuseTicks() {
        return this.entityData.get(DATA_FUSE);
    }

    public int getHolderId() {
        return this.entityData.get(DATA_HOLDER_ID);
    }

    public boolean isHeld() {
        return getHolderId() >= 0;
    }

    public void ignite() {
        if (!isLit()) {
            this.entityData.set(DATA_LIT, true);
            this.entityData.set(DATA_FUSE, MAX_FUSE_TICKS);
            this.level().playSound(null, this.blockPosition(), SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 0.85f, 1.25f);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
            tryGrabOrThrow(sp);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    /** Authentic 1996 SM64 Bob-omb Pick-Up & Throw ([B] Punch / Attack)! */
    public boolean tryGrabOrThrow(ServerPlayer player) {
        if (!this.isAlive() || airborneThrown) {
            return false;
        }
        int holderId = getHolderId();
        if (holderId == player.getId()) {
            // Throw Bob-omb forward!
            this.entityData.set(DATA_HOLDER_ID, -1);
            this.noPhysics = false;
            this.airborneThrown = true;
            this.thrownTicks = 0;
            ignite();
            Vec3 look = player.getLookAngle();
            Vec3 horiz = new Vec3(look.x, 0.0, look.z);
            if (horiz.lengthSqr() < 1e-4) {
                horiz = new Vec3(0.0, 0.0, 1.0);
            } else {
                horiz = horiz.normalize();
            }
            this.setPos(player.getX() + horiz.x * 0.9, player.getY() + 0.95, player.getZ() + horiz.z * 0.9);
            this.setDeltaMovement(horiz.x * 0.92, 0.44, horiz.z * 0.92);
            this.hurtMarked = true;
            this.level().playSound(null, this.blockPosition(), ModSounds.JUMP_1.get(), SoundSource.PLAYERS, 0.9f, 1.15f);
            return true;
        }
        if (holderId >= 0) {
            return false;
        }
        // Pick up Bob-omb in Mario's hands!
        this.entityData.set(DATA_HOLDER_ID, player.getId());
        this.noPhysics = true;
        this.getNavigation().stop();
        this.setTarget(null);
        this.level().playSound(null, this.blockPosition(), ModSounds.JUMP_1.get(), SoundSource.PLAYERS, 0.85f, 1.3f);
        return true;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.35, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 9.0f));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        if (isHeld()) {
            Entity holder = this.level().getEntity(getHolderId());
            if (holder instanceof Player p && p.isAlive() && !p.isSpectator()) {
                Vec3 look = p.getLookAngle();
                Vec3 horiz = new Vec3(look.x, 0.0, look.z);
                if (horiz.lengthSqr() > 1e-4) {
                    horiz = horiz.normalize();
                } else {
                    horiz = new Vec3(0.0, 0.0, 1.0);
                }
                double hx = p.getX() + horiz.x * 0.65;
                double hy = p.getY() + 0.68;
                double hz = p.getZ() + horiz.z * 0.65;
                this.setPos(hx, hy, hz);
                this.setDeltaMovement(Vec3.ZERO);
                this.yBodyRot = p.getYRot();
                this.setYRot(p.getYRot());
                this.yBodyRotO = this.yBodyRot;
                this.xo = hx;
                this.yo = hy;
                this.zo = hz;
                if (!this.level().isClientSide && isLit()) {
                    int fuse = getFuseTicks() - 1;
                    this.entityData.set(DATA_FUSE, fuse);
                    if (fuse <= 0) {
                        this.entityData.set(DATA_HOLDER_ID, -1);
                        this.noPhysics = false;
                        explodeHarmlessly();
                    }
                }
                return;
            } else if (!this.level().isClientSide) {
                this.entityData.set(DATA_HOLDER_ID, -1);
                this.noPhysics = false;
            }
        }

        super.tick();
        if (this.level().isClientSide) {
            if (isLit() ? (this.tickCount % 2 == 0) : (this.tickCount % 7 == 0)) {
                final int pt = isLit() ? Sm64ParticlePacket.FLAME : Sm64ParticlePacket.WALK_SMOKE;
                final double fx = this.getX();
                final double fy = this.getY() + 0.95;
                final double fz = this.getZ();
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                        net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.synota.mario64.client.sm64.Sm64ParticleManager.spawnBurst(
                                pt, fx, fy, fz, 1, 0.14f, isLit() ? 0.85f : 0.55f, 0xFFFFFF)
                );
            }
            return;
        }

        if (airborneThrown) {
            thrownTicks++;
            if (thrownTicks > 4 && (this.onGround() || this.horizontalCollision || thrownTicks > 45)) {
                explodeHarmlessly();
                return;
            }
        } else if (this.getDeltaMovement().y <= 0.08) {
            double fy = Sm64ServerCollision.sampleFloorY(this.getX(), this.getY(), this.getZ());
            if (!Double.isNaN(fy) && Math.abs(this.getY() - fy) <= 0.95) {
                this.setPos(this.getX(), fy, this.getZ());
                this.setOnGround(true);
            }
        }

        if (!isLit() && this.getTarget() != null && this.distanceToSqr(this.getTarget()) < 49.0) {
            ignite();
        }

        if (isLit()) {
            int fuse = getFuseTicks() - 1;
            this.entityData.set(DATA_FUSE, fuse);
            if (fuse <= 0 || (!airborneThrown && this.getTarget() != null && this.distanceToSqr(this.getTarget()) < 2.2)) {
                explodeHarmlessly();
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean res = super.hurt(source, amount);
        if (res && !this.level().isClientSide) {
            ignite();
        }
        return res;
    }

    private void explodeHarmlessly() {
        if (this.level() instanceof ServerLevel serverLevel) {
            // Authentic 1996 SM64 Bob-omb explosion (ZERO block destruction, ZERO vanilla MC explosion puffs!)
            Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.EXPLOSION, getX(), getY() + 0.45, getZ(), 10, 1.0f, 1.35f);
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.85f, 1.0f);
            net.minecraft.world.phys.AABB blast = this.getBoundingBox().inflate(2.4);
            for (ServerPlayer sp : serverLevel.getEntitiesOfClass(ServerPlayer.class, blast, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
                Sm64Network.sendToPlayer(sp, new Sm64HealthPacket(-2, getX(), getY() + 0.4, getZ()));
            }
            // Pop a Yellow Coin on blast!
            CoinEntity coin = ModEntities.YELLOW_COIN.get().create(serverLevel);
            if (coin != null) {
                coin.moveTo(this.getX(), this.getY() + 0.5, this.getZ(), 0, 0);
                coin.setDeltaMovement(0, 0.36, 0);
                coin.enableDropPhysics();
                serverLevel.addFreshEntity(coin);
            }
        }
        this.discard();
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }
}
