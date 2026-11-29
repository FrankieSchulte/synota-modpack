package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64ServerCollision;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModItems;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Authentic 1996 SM64 King Bob-omb — Mustachioed Monarch atop Bob-omb Summit!
 *  - Full 30-bone skeletal N64 animations (5=idle, 11=stomp walk, 7=held overhead kicking, 2=flat stunned, 10=recover, 8=jump)
 *  - Run behind King Bob-omb & Right-Click or Punch to GRAB him overhead, then click/punch again to THROW him!
 *  - 3 throws inside the summit arena defeat him (classic SM64!), spawning Star #1 & dropping the Red Plumber's Cap!
 *  - Ground Pounds also dizzy-stun him for easy grabs or bonus damage!
 */
public class KingBobOmbEntity extends Monster {
    private static final EntityDataAccessor<Integer> DATA_STUN_TICKS =
            SynchedEntityData.defineId(KingBobOmbEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HOLDER_ID =
            SynchedEntityData.defineId(KingBobOmbEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_ID =
            SynchedEntityData.defineId(KingBobOmbEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_THROWS_TAKEN =
            SynchedEntityData.defineId(KingBobOmbEntity.class, EntityDataSerializers.INT);

    private int throwCooldown = 100;
    private int holdTicks = 0;
    private boolean airborneThrown = false;
    private int thrownAirTicks = 0;
    private ServerPlayer lastThrower = null;

    public KingBobOmbEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 40;
        this.setPersistenceRequired();
        this.setCustomName(Component.literal("King Bob-omb").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.MOVEMENT_SPEED, 0.21)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
                .add(Attributes.FOLLOW_RANGE, 18.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STUN_TICKS, 0);
        this.entityData.define(DATA_HOLDER_ID, -1);
        this.entityData.define(DATA_ANIM_ID, 5);
        this.entityData.define(DATA_THROWS_TAKEN, 0);
    }

    public int getStunTicks() {
        return this.entityData.get(DATA_STUN_TICKS);
    }

    public boolean isStunned() {
        return getStunTicks() > 0;
    }

    public int getHolderId() {
        return this.entityData.get(DATA_HOLDER_ID);
    }

    public boolean isHeld() {
        return getHolderId() >= 0;
    }

    public int getAnimId() {
        return this.entityData.get(DATA_ANIM_ID);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 0.95, false));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0f));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
            tryGrabOrThrow(sp);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    /**
     * Authentic 1996 SM64 behind-the-back Grab & Throw mechanic!
     * Called on Right-Click OR Mario Punch/Dive near King Bob-omb.
     */
    public boolean tryGrabOrThrow(ServerPlayer player) {
        if (!this.isAlive() || airborneThrown) {
            return false;
        }
        int holderId = getHolderId();
        if (holderId == player.getId()) {
            // THROW King Bob-omb forward!
            releaseAndThrow(player);
            return true;
        }
        if (holderId >= 0) {
            return false; // Already held by another player
        }

        // Check if player is behind King Bob-omb (or King Bob-omb is currently dizzy-stunned)!
        double bodyRad = Math.toRadians(this.yBodyRot);
        Vec3 kingForward = new Vec3(-Math.sin(bodyRad), 0.0, Math.cos(bodyRad));
        Vec3 toPlayer = player.position().subtract(this.position());
        Vec3 toPlayerHoriz = new Vec3(toPlayer.x, 0.0, toPlayer.z);
        double dot = toPlayerHoriz.lengthSqr() > 1e-4 ? kingForward.dot(toPlayerHoriz.normalize()) : 0.0;

        if (dot < 0.15 || isStunned()) {
            this.entityData.set(DATA_HOLDER_ID, player.getId());
            this.entityData.set(DATA_ANIM_ID, 7); // 7 = held overhead struggling!
            this.holdTicks = 0;
            this.noPhysics = true;
            this.getNavigation().stop();
            this.level().playSound(null, this.blockPosition(), ModSounds.JUMP_2.get(), SoundSource.PLAYERS, 1.0f, 0.85f);
            player.displayClientMessage(
                    Component.literal("★ Grabbed King Bob-omb! Press Attack or Right-Click to THROW him!")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    true
            );
            return true;
        } else {
            player.displayClientMessage(
                    Component.literal("King Bob-omb: \"Hah! You can't grab me from the front — get behind me!\"")
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
            return false;
        }
    }

    private void releaseAndThrow(ServerPlayer thrower) {
        this.entityData.set(DATA_HOLDER_ID, -1);
        this.noPhysics = false;
        this.airborneThrown = true;
        this.thrownAirTicks = 0;
        this.lastThrower = thrower;
        this.entityData.set(DATA_ANIM_ID, 8); // airborne tumbling!

        Vec3 look = thrower.getLookAngle();
        Vec3 horiz = new Vec3(look.x, 0.0, look.z);
        if (horiz.lengthSqr() < 1e-4) {
            horiz = new Vec3(0.0, 0.0, 1.0);
        } else {
            horiz = horiz.normalize();
        }
        this.setPos(thrower.getX() + horiz.x * 1.1, thrower.getY() + 1.4, thrower.getZ() + horiz.z * 1.1);
        this.setDeltaMovement(horiz.x * 0.92, 0.56, horiz.z * 0.92);
        this.hurtMarked = true;
        this.level().playSound(null, this.blockPosition(), ModSounds.CANNON_FIRE.get(), SoundSource.PLAYERS, 0.95f, 1.15f);
    }

    /** Called by Sm64MovementPhysics when a player lands an SM64 Ground Pound on or beside King Bob-omb! */
    public void onGroundPoundHit(ServerPlayer attacker) {
        if (!this.isAlive() || isHeld()) {
            return;
        }
        com.synota.mario64.dimension.Sm64DimensionEvents.runSm64Attack(
                () -> this.hurt(this.damageSources().playerAttack(attacker), 18.0f)
        );
        this.entityData.set(DATA_STUN_TICKS, 55);
        this.entityData.set(DATA_ANIM_ID, 2);
        this.level().playSound(null, this.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.HOSTILE, 1.2f, 0.75f);
        if (this.level() instanceof ServerLevel sl) {
            Sm64ParticlePacket.send(sl, Sm64ParticlePacket.STOMP_SMOKE, getX(), getY() + 0.4, getZ(), 8, 1.1f, 1.15f);
            Sm64ParticlePacket.send(sl, Sm64ParticlePacket.SPARKLE, getX(), getY() + 2.4, getZ(), 8, 0.75f, 0.95f, 0xFFE866);
        }
        attacker.displayClientMessage(
                Component.literal("★ GROUND POUND! King Bob-omb is dizzy — grab him from behind!")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                true
        );
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (isStunned() && this.tickCount % 4 == 0) {
                double ang = this.tickCount * 0.45;
                final double sx = getX() + Math.cos(ang) * 0.9;
                final double sy = getY() + 2.45;
                final double sz = getZ() + Math.sin(ang) * 0.9;
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                        net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.synota.mario64.client.sm64.Sm64ParticleManager.spawnBurst(
                                Sm64ParticlePacket.SPARKLE, sx, sy, sz, 1, 0.15f, 0.8f, 0xFFE866)
                );
            }
            return;
        }

        // 1. Currently carried overhead by a player!
        int holderId = getHolderId();
        if (holderId >= 0) {
            Entity holder = this.level().getEntity(holderId);
            if (!(holder instanceof ServerPlayer sp) || !sp.isAlive() || sp.isRemoved() || ++holdTicks > 130) {
                this.entityData.set(DATA_HOLDER_ID, -1);
                this.noPhysics = false;
                this.entityData.set(DATA_ANIM_ID, 5);
                return;
            }
            this.setPos(sp.getX(), sp.getY() + 1.55, sp.getZ());
            this.setDeltaMovement(Vec3.ZERO);
            this.setYRot(sp.getYRot());
            this.yBodyRot = sp.getYRot();
            this.entityData.set(DATA_ANIM_ID, 7);
            return;
        }

        // 2. Currently flying through the air after being thrown!
        if (airborneThrown) {
            thrownAirTicks++;
            if (thrownAirTicks > 5 && (this.onGround() || thrownAirTicks > 45)) {
                airborneThrown = false;
                onThrownImpact();
            }
            return;
        }

        // 3. Keep King Bob-omb proudly inside his circular summit arena & glued smoothly to N64 summit terrain!
        if (this.getDeltaMovement().y <= 0.08) {
            double fy = Sm64ServerCollision.sampleFloorY(this.getX(), this.getY(), this.getZ());
            if (!Double.isNaN(fy) && Math.abs(this.getY() - fy) <= 1.05) {
                this.setPos(this.getX(), fy, this.getZ());
                this.setOnGround(true);
            }
        }
        Vec3 arenaCenter = Sm64Dimension.SUMMIT_ARENA_CENTER;
        double dx = this.getX() - arenaCenter.x;
        double dz = this.getZ() - arenaCenter.z;
        double distSq = dx * dx + dz * dz;
        if (distSq > 84.0 || this.getY() < arenaCenter.y - 4.0) {
            this.entityData.set(DATA_ANIM_ID, 8);
            if (this.getY() < arenaCenter.y - 4.0) {
                this.teleportTo(arenaCenter.x, arenaCenter.y + 0.5, arenaCenter.z);
            } else {
                Vec3 pull = arenaCenter.subtract(this.position()).normalize().scale(0.35);
                this.setDeltaMovement(pull.x, 0.25, pull.z);
            }
        }

        int stun = getStunTicks();
        if (stun > 0) {
            this.entityData.set(DATA_STUN_TICKS, stun - 1);
            this.entityData.set(DATA_ANIM_ID, stun > 18 ? 2 : 10); // 2 = flat stunned, 10 = getting back up!
            this.getNavigation().stop();
            return;
        }

        // Choose idle (5) vs heavy stomping walk (11)
        double hSpeed = this.getDeltaMovement().horizontalDistance();
        this.entityData.set(DATA_ANIM_ID, hSpeed > 0.025 ? 11 : 5);

        if (this.getTarget() != null && this.getTarget().isAlive() && this.distanceToSqr(this.getTarget()) < 225.0) {
            if (--throwCooldown <= 0) {
                throwCooldown = 130;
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
        }
    }

    private void onThrownImpact() {
        Vec3 arenaCenter = Sm64Dimension.SUMMIT_ARENA_CENTER;
        double dx = this.getX() - arenaCenter.x;
        double dz = this.getZ() - arenaCenter.z;
        boolean insideSummit = (dx * dx + dz * dz) <= 105.0 && this.getY() >= arenaCenter.y - 3.5;

        if (!insideSummit) {
            // Classic 1996 SM64: throwing King Bob-omb off the summit doesn't count — he hops back up!
            this.teleportTo(arenaCenter.x, arenaCenter.y + 1.0, arenaCenter.z);
            this.entityData.set(DATA_ANIM_ID, 8);
            this.level().playSound(null, this.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.HOSTILE, 1.1f, 0.8f);
            if (lastThrower != null) {
                lastThrower.displayClientMessage(
                        Component.literal("King Bob-omb: \"Hey! Don't throw me off the mountain — fight me on the summit!\"")
                                .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                        true
                );
            }
            return;
        }

        int throwsTaken = this.entityData.get(DATA_THROWS_TAKEN) + 1;
        this.entityData.set(DATA_THROWS_TAKEN, throwsTaken);
        this.entityData.set(DATA_STUN_TICKS, 55);
        this.entityData.set(DATA_ANIM_ID, 2);
        this.level().playSound(null, this.blockPosition(), ModSounds.GROUND_POUND_THUD.get(), SoundSource.HOSTILE, 1.3f, 0.65f);
        if (this.level() instanceof ServerLevel sl) {
            Sm64ParticlePacket.send(sl, Sm64ParticlePacket.EXPLOSION, getX(), getY() + 0.6, getZ(), 8, 1.0f, 1.3f);
            Sm64ParticlePacket.send(sl, Sm64ParticlePacket.STOMP_SMOKE, getX(), getY() + 0.15, getZ(), 10, 1.4f, 1.25f);
        }

        DamageSource dmg = (lastThrower != null)
                ? this.damageSources().playerAttack(lastThrower)
                : this.damageSources().generic();
        // 3 authentic throws = defeat (42 * 3 = 126 > 120 max HP)!
        com.synota.mario64.dimension.Sm64DimensionEvents.runSm64Attack(() -> this.hurt(dmg, 42.0f));
        if (lastThrower != null && this.isAlive()) {
            lastThrower.displayClientMessage(
                    Component.literal("★ BOOM! King Bob-omb slammed! (" + throwsTaken + " / 3 throws!)")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    true
            );
        }
    }

    @Override
    public void die(DamageSource source) {
        this.entityData.set(DATA_HOLDER_ID, -1);
        this.noPhysics = false;
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.EXPLOSION, getX(), getY() + 1.0, getZ(), 12, 1.35f, 1.85f);
            Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.SPARKLE, getX(), getY() + 1.5, getZ(), 20, 1.25f, 1.2f, 0xFFE866);
            serverLevel.playSound(null, this.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.3f, 1.0f);

            Vec3 center = Sm64Dimension.SUMMIT_ARENA_CENTER;
            PowerStarEntity star = ModEntities.POWER_STAR.get().create(serverLevel);
            if (star != null) {
                star.configure(Sm64Stars.KING_BOBOMB_SUMMIT);
                star.moveTo(center.x, center.y + 1.1, center.z, 0.0f, 0.0f);
                serverLevel.addFreshEntity(star);
            }

            ItemEntity capDrop = new ItemEntity(
                    serverLevel,
                    center.x + 1.2, center.y + 0.8, center.z,
                    new ItemStack(ModItems.PLUMBERS_CAP.get())
            );
            capDrop.setGlowingTag(true);
            serverLevel.addFreshEntity(capDrop);

            for (ServerPlayer sp : serverLevel.players()) {
                if (sp.distanceToSqr(this) < 64.0 * 64.0) {
                    sp.sendSystemMessage(
                            Component.literal("★ King Bob-omb has been defeated! Claim your Summit Power Star and the Red Plumber's Cap!")
                                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    );
                }
            }
        }
        super.die(source);
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }
}
