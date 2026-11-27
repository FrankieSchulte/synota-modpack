package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModItems;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * King Bob-omb — Mustachioed Monarch atop Bob-omb Summit!
 * Has a summit arena Boss Bar, charges & tosses mini Bob-ombs, takes 2.5x bonus damage + dizzy stun
 * from SM64 Ground Pounds, and upon defeat spawns Star #1 and drops the Red Plumber's Cap!
 */
public class KingBobOmbEntity extends Monster {
    private static final EntityDataAccessor<Integer> DATA_STUN_TICKS =
            SynchedEntityData.defineId(KingBobOmbEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.literal("★ King Bob-omb — Monarch of the Summit ★").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_10
    );

    private int throwCooldown = 80;
    private int slamCooldown = 110;

    public KingBobOmbEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 40;
        this.setPersistenceRequired();
        this.setCustomName(Component.literal("King Bob-omb").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75)
                .add(Attributes.FOLLOW_RANGE, 18.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STUN_TICKS, 0);
    }

    public int getStunTicks() {
        return this.entityData.get(DATA_STUN_TICKS);
    }

    public boolean isStunned() {
        return getStunTicks() > 0;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.05, false));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0f));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Called by Sm64MovementPhysics when a player lands an SM64 Ground Pound on or beside King Bob-omb! */
    public void onGroundPoundHit(ServerPlayer attacker) {
        if (!this.isAlive()) {
            return;
        }
        this.hurt(this.damageSources().playerAttack(attacker), 22.0f);
        this.entityData.set(DATA_STUN_TICKS, 45);
        this.level().playSound(null, this.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.HOSTILE, 1.2f, 0.75f);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + 2.3, getZ(), 24, 0.8, 0.5, 0.8, 0.15);
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2.5, getZ(), 12, 0.7, 0.3, 0.7, 0.05);
        }
        attacker.displayClientMessage(
                Component.literal("★ SUPER GROUND POUND! King Bob-omb is dizzy! (2.5x Bonus Damage)")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                true
        );
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (isStunned() && this.tickCount % 3 == 0) {
                double ang = this.tickCount * 0.45;
                this.level().addParticle(
                        ParticleTypes.END_ROD,
                        getX() + Math.cos(ang) * 0.9,
                        getY() + 2.45,
                        getZ() + Math.sin(ang) * 0.9,
                        0, 0.01, 0
                );
            }
            return;
        }

        bossEvent.setProgress(this.getHealth() / this.getMaxHealth());

        // Keep King Bob-omb proudly inside his circular summit arena!
        Vec3 arenaCenter = Sm64Dimension.SUMMIT_ARENA_CENTER;
        double dx = this.getX() - arenaCenter.x;
        double dz = this.getZ() - arenaCenter.z;
        double distSq = dx * dx + dz * dz;
        if (distSq > 84.0 || this.getY() < arenaCenter.y - 4.0) {
            Vec3 pull = arenaCenter.subtract(this.position()).normalize().scale(0.35);
            if (this.getY() < arenaCenter.y - 4.0) {
                this.teleportTo(arenaCenter.x, arenaCenter.y + 0.5, arenaCenter.z);
            } else {
                this.setDeltaMovement(pull.x, 0.25, pull.z);
            }
        }

        int stun = getStunTicks();
        if (stun > 0) {
            this.entityData.set(DATA_STUN_TICKS, stun - 1);
            this.getNavigation().stop();
            return;
        }

        if (this.getTarget() != null && this.getTarget().isAlive() && this.distanceToSqr(this.getTarget()) < 225.0) {
            // Toss a playful wind-up Bob-omb periodically!
            if (--throwCooldown <= 0) {
                throwCooldown = 115;
                if (this.level() instanceof ServerLevel sl) {
                    BobOmbEntity minion = ModEntities.BOB_OMB.get().create(sl);
                    if (minion != null) {
                        Vec3 dir = this.getTarget().position().subtract(this.position()).normalize();
                        minion.moveTo(getX() + dir.x * 1.4, getY() + 1.5, getZ() + dir.z * 1.4, this.getYRot(), 0);
                        minion.setDeltaMovement(dir.x * 0.45, 0.38, dir.z * 0.45);
                        minion.ignite();
                        sl.addFreshEntity(minion);
                        sl.playSound(null, this.blockPosition(), ModSounds.CANNON_FIRE.get(), SoundSource.HOSTILE, 0.65f, 1.35f);
                    }
                }
            }

            // Telegraphed royal jump stomp
            if (--slamCooldown <= 0 && this.onGround()) {
                slamCooldown = 130;
                Vec3 dir = this.getTarget().position().subtract(this.position());
                Vec3 horiz = new Vec3(dir.x, 0, dir.z).normalize();
                this.setDeltaMovement(horiz.x * 0.42, 0.55, horiz.z * 0.42);
                this.level().playSound(null, this.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.HOSTILE, 0.9f, 0.7f);
            }
        }
    }

    @Override
    public void die(DamageSource source) {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            // Dramatic royal celebration burst (NO block damage!)
            serverLevel.explode(this, getX(), getY() + 1.0, getZ(), 0.0f, Level.ExplosionInteraction.NONE);
            serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.2, getZ(), 2, 0.4, 0.4, 0.4, 0);
            serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 1.5, getZ(), 60, 1.0, 1.0, 1.0, 0.25);
            serverLevel.playSound(null, this.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.3f, 1.0f);

            // Spawn Star #1 (Big Bob-omb on the Summit) at arena center!
            Vec3 center = Sm64Dimension.SUMMIT_ARENA_CENTER;
            PowerStarEntity star = ModEntities.POWER_STAR.get().create(serverLevel);
            if (star != null) {
                star.configure(Sm64Stars.KING_BOBOMB_SUMMIT);
                star.moveTo(center.x, center.y + 1.1, center.z, 0.0f, 0.0f);
                serverLevel.addFreshEntity(star);
            }

            // Drop the keepsake Red Plumber's Cap!
            ItemEntity capDrop = new ItemEntity(
                    serverLevel,
                    center.x + 1.2, center.y + 0.8, center.z,
                    new ItemStack(ModItems.PLUMBERS_CAP.get())
            );
            capDrop.setGlowingTag(true);
            serverLevel.addFreshEntity(capDrop);

            for (ServerPlayer sp : bossEvent.getPlayers()) {
                sp.sendSystemMessage(
                        Component.literal("★ King Bob-omb has been defeated! Claim your Summit Power Star and the Red Plumber's Cap!")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                );
            }
        }
        super.die(source);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }
}
