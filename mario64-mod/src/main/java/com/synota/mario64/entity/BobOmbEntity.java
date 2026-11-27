package com.synota.mario64.entity;

import com.synota.mario64.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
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

/**
 * Wind-up walking Bob-omb with spinning golden back key!
 * Lights its fuse when spotting a player, chases rapidly while flashing, and explodes WITHOUT breaking any blocks!
 */
public class BobOmbEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_LIT =
            SynchedEntityData.defineId(BobOmbEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FUSE =
            SynchedEntityData.defineId(BobOmbEntity.class, EntityDataSerializers.INT);

    private static final int MAX_FUSE_TICKS = 70;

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
    }

    public boolean isLit() {
        return this.entityData.get(DATA_LIT);
    }

    public int getFuseTicks() {
        return this.entityData.get(DATA_FUSE);
    }

    public void ignite() {
        if (!isLit()) {
            this.entityData.set(DATA_LIT, true);
            this.entityData.set(DATA_FUSE, MAX_FUSE_TICKS);
            this.level().playSound(null, this.blockPosition(), SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 0.85f, 1.25f);
        }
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
        super.tick();
        if (this.level().isClientSide) {
            if (isLit() || this.tickCount % 6 == 0) {
                this.level().addParticle(
                        isLit() ? ParticleTypes.FLAME : ParticleTypes.SMOKE,
                        this.getX(), this.getY() + 0.95, this.getZ(),
                        0.0, 0.04, 0.0
                );
            }
            return;
        }

        if (!isLit() && this.getTarget() != null && this.distanceToSqr(this.getTarget()) < 49.0) {
            ignite();
        }

        if (isLit()) {
            int fuse = getFuseTicks() - 1;
            this.entityData.set(DATA_FUSE, fuse);
            if (fuse <= 0 || (this.getTarget() != null && this.distanceToSqr(this.getTarget()) < 2.2)) {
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
            // NEVER breaks blocks!
            serverLevel.explode(this, this.getX(), this.getY() + 0.4, this.getZ(), 2.2f, Level.ExplosionInteraction.NONE);
            serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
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
