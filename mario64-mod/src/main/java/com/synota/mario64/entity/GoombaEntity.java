package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64ServerCollision;
import com.synota.mario64.movement.Sm64MovementPhysics;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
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
 * Stompable SM64 Goomba!
 * Landing or Ground-Pounding on its head squashes it flat, bounces you upward, and pops out a Yellow Coin!
 */
public class GoombaEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_SQUASHED =
            SynchedEntityData.defineId(GoombaEntity.class, EntityDataSerializers.BOOLEAN);

    private int squashTicks = 0;

    public GoombaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 2;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SQUASHED, false);
    }

    public boolean isSquashed() {
        return this.entityData.get(DATA_SQUASHED);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (isSquashed()) {
            this.setDeltaMovement(Vec3.ZERO);
            if (!this.level().isClientSide) {
                squashTicks++;
                if (squashTicks >= 7) {
                    popYellowCoin();
                    this.discard();
                }
            }
            return;
        }

        // Smoothly glue Goomba onto curved 1:1 N64 slopes (dedicated-server-safe floor sampler!)
        if (!this.level().isClientSide && this.getDeltaMovement().y <= 0.08) {
            double fy = Sm64ServerCollision.sampleFloorY(this.getX(), this.getY(), this.getZ());
            if (!Double.isNaN(fy) && Math.abs(this.getY() - fy) <= 0.95) {
                this.setPos(this.getX(), fy, this.getZ());
                this.setOnGround(true);
            }
        }

        // Check for classic Mario head-stomp or descending Ground Pound (NEVER damages Mario!)
        if (!this.level().isClientSide) {
            for (Player player : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(0.42, 0.50, 0.42))) {
                if (player.isSpectator() || !player.isAlive()) {
                    continue;
                }
                boolean groundPounding = Sm64MovementPhysics.isPlayerGroundPounding(player);
                boolean fallingOntoHead = player.getDeltaMovement().y < -0.05 && player.getY() >= this.getY() + 0.22;
                if (groundPounding || fallingOntoHead) {
                    squashBy(player, !groundPounding);
                    break;
                }
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (isSquashed()) {
            return false;
        }
        // Protect ground-pounding or descending Mario from EVER taking contact damage when crushing a Goomba!
        if (target instanceof Player p) {
            boolean gp = Sm64MovementPhysics.isPlayerGroundPounding(p);
            if (gp || p.getDeltaMovement().y < -0.04 || p.getY() >= this.getY() + 0.18) {
                squashBy(p, !gp);
                return false;
            }
        }
        return super.doHurtTarget(target);
    }

    public void squashBy(Player player, boolean bouncePlayer) {
        if (isSquashed()) {
            return;
        }
        this.entityData.set(DATA_SQUASHED, true);
        this.squashTicks = 0;
        this.setTarget(null);
        this.level().playSound(null, this.blockPosition(), ModSounds.GOOMBA_STOMP.get(), SoundSource.HOSTILE, 0.9f, 1.05f);
        if (this.level() instanceof ServerLevel serverLevel) {
            Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.WALK_SMOKE, getX(), getY() + 0.25, getZ(), 6, 0.45f, 0.9f);
        }
        if (bouncePlayer && player != null) {
            Vec3 m = player.getDeltaMovement();
            player.setDeltaMovement(m.x, 0.54, m.z);
            player.hurtMarked = true;
            player.resetFallDistance();
        }
    }

    @Override
    public void die(DamageSource source) {
        if (!isSquashed() && !this.level().isClientSide) {
            popYellowCoin();
        }
        super.die(source);
    }

    private void popYellowCoin() {
        if (this.level() instanceof ServerLevel serverLevel) {
            CoinEntity coin = ModEntities.YELLOW_COIN.get().create(serverLevel);
            if (coin != null) {
                coin.moveTo(this.getX(), this.getY() + 0.45, this.getZ(), 0.0f, 0.0f);
                coin.setDeltaMovement((random.nextDouble() - 0.5) * 0.14, 0.32, (random.nextDouble() - 0.5) * 0.14);
                coin.enableDropPhysics();
                serverLevel.addFreshEntity(coin);
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }
}
