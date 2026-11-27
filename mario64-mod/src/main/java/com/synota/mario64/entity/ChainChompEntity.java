package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Giant snapping metallic Chain Chomp tethered by 3D iron chain links to its wooden stake!
 * Ground-pounding its wooden stake 3 times drives the stake into the earth, snaps the chain,
 * opens the iron-barred gate, and spawns Star #2 (Behind Chain Chomp's Gate)!
 */
public class ChainChompEntity extends PathfinderMob {
    private static final EntityDataAccessor<BlockPos> DATA_ANCHOR =
            SynchedEntityData.defineId(ChainChompEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_STAKE_HITS =
            SynchedEntityData.defineId(ChainChompEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FREED =
            SynchedEntityData.defineId(ChainChompEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_JAW_OPEN =
            SynchedEntityData.defineId(ChainChompEntity.class, EntityDataSerializers.FLOAT);

    private static final double LEASH_RADIUS = 6.2;

    private int lungeCooldown = 0;
    private int freedTicks = 0;

    public ChainChompEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ANCHOR, Sm64Dimension.CHAIN_CHOMP_STAKE_BASE);
        this.entityData.define(DATA_STAKE_HITS, 0);
        this.entityData.define(DATA_FREED, false);
        this.entityData.define(DATA_JAW_OPEN, 0.25f);
    }

    public BlockPos getAnchorPos() {
        return this.entityData.get(DATA_ANCHOR);
    }

    public void setAnchorPos(BlockPos pos) {
        this.entityData.set(DATA_ANCHOR, pos);
    }

    public int getStakeHits() {
        return this.entityData.get(DATA_STAKE_HITS);
    }

    public boolean isFreed() {
        return this.entityData.get(DATA_FREED);
    }

    public float getJawOpen() {
        return this.entityData.get(DATA_JAW_OPEN);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Chain Chomp is indestructible to weapons — free it by Ground-Pounding its wooden stake 3 times!
        if (!this.level().isClientSide && source.getEntity() instanceof ServerPlayer sp) {
            sp.displayClientMessage(
                    Component.literal("Tip: Ground-Pound (Jump + Sneak) the wooden stake 3 times to free Chain Chomp!")
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
            this.level().playSound(null, this.blockPosition(), ModSounds.CHOMP_BARK.get(), SoundSource.HOSTILE, 0.9f, 1.0f);
        }
        return false;
    }

    public boolean onStakeGroundPounded(ServerLevel level, ServerPlayer player) {
        if (isFreed()) {
            return false;
        }
        int hits = getStakeHits() + 1;
        this.entityData.set(DATA_STAKE_HITS, hits);

        BlockPos base = getAnchorPos();
        // Drive the 3-block wooden stake lower with each Ground Pound!
        if (hits == 1) {
            level.setBlockAndUpdate(base.above(3), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(base.above(2), Blocks.OAK_SLAB.defaultBlockState());
        } else if (hits == 2) {
            level.setBlockAndUpdate(base.above(2), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(base.above(1), Blocks.OAK_SLAB.defaultBlockState());
        } else {
            level.setBlockAndUpdate(base.above(1), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(base, Blocks.OAK_SLAB.defaultBlockState());
        }

        level.playSound(null, base, ModSounds.GROUND_POUND_THUD.get(), SoundSource.BLOCKS, 1.1f, 0.85f + hits * 0.12f);
        level.sendParticles(ParticleTypes.CRIT, base.getX() + 0.5, base.getY() + 1.2, base.getZ() + 0.5, 20, 0.5, 0.4, 0.5, 0.14);

        if (hits < 3) {
            player.displayClientMessage(
                    Component.literal("Chain Chomp's stake driven down! (" + hits + " / 3 Ground Pounds)")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    true
            );
            return true;
        }

        // 3rd Ground Pound: BREAK FREE! Smash the iron-barred star gate and spawn Star #2!
        this.entityData.set(DATA_FREED, true);
        Sm64SavedData.get(level).setChainChompFreed(true);

        // Open the iron bars gate at X=-26, Y=66..69, Z=593..597
        for (int y = 66; y <= 69; y++) {
            for (int z = 593; z <= 597; z++) {
                level.setBlockAndUpdate(new BlockPos(-26, y, z), Blocks.AIR.defaultBlockState());
            }
        }

        level.playSound(null, this.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.2f, 1.0f);
        level.playSound(null, this.blockPosition(), ModSounds.CHOMP_BARK.get(), SoundSource.HOSTILE, 1.2f, 1.25f);
        level.sendParticles(ParticleTypes.EXPLOSION, -26.0, 67.5, 595.0, 6, 0.8, 0.8, 1.2, 0.05);

        // Spawn Star #2 cleanly in the freed yard!
        Vec3 starPos = Sm64Dimension.CHAIN_CHOMP_STAR_POS;
        PowerStarEntity star = ModEntities.POWER_STAR.get().create(level);
        if (star != null) {
            star.configure(Sm64Stars.CHAIN_CHOMP_FREED);
            star.moveTo(starPos.x, starPos.y, starPos.z, 0.0f, 0.0f);
            level.addFreshEntity(star);
        }

        player.sendSystemMessage(
                Component.literal("★ Chain Chomp broke free and smashed open the gate! Grab the Power Star!")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
        );
        // Joyful bounding leap away!
        this.setDeltaMovement(-0.55, 0.72, 0.1);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        // Animate rhythmic snapping jaws
        float jaw = (float) (0.28 + 0.28 * Math.abs(Math.sin(this.tickCount * 0.28)));
        this.entityData.set(DATA_JAW_OPEN, jaw);

        if (isFreed()) {
            freedTicks++;
            if (this.onGround() && freedTicks < 55) {
                this.setDeltaMovement(-0.48, 0.58, (random.nextDouble() - 0.5) * 0.2);
                this.level().playSound(null, this.blockPosition(), ModSounds.CHOMP_BARK.get(), SoundSource.HOSTILE, 0.8f, 1.2f);
            }
            if (freedTicks > 60) {
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.0, getZ(), 24, 0.8, 0.8, 0.8, 0.08);
                }
                this.discard();
            }
            return;
        }

        Vec3 anchor = Vec3.atCenterOf(getAnchorPos()).add(0, 0.8, 0);
        Vec3 toEntity = this.position().subtract(anchor);
        double dist = toEntity.horizontalDistance();

        if (lungeCooldown > 0) {
            lungeCooldown--;
        }

        // Look for nearby players to lunge at!
        Player target = this.level().getNearestPlayer(this, 10.5);
        if (target != null && !target.isCreative() && !target.isSpectator()) {
            Vec3 toPlayer = target.position().subtract(this.position());
            float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0f;
            this.setYRot(yaw);
            this.yBodyRot = yaw;
            this.yHeadRot = yaw;

            if (lungeCooldown == 0 && this.onGround()) {
                Vec3 dir = new Vec3(toPlayer.x, 0, toPlayer.z).normalize();
                this.setDeltaMovement(dir.x * 0.58, 0.36, dir.z * 0.58);
                this.entityData.set(DATA_JAW_OPEN, 0.82f);
                this.level().playSound(null, this.blockPosition(), ModSounds.CHOMP_BARK.get(), SoundSource.HOSTILE, 0.95f, 0.92f);
                lungeCooldown = 28;
            }

            // Bite knockback on direct contact
            if (this.getBoundingBox().inflate(0.25).intersects(target.getBoundingBox()) && this.tickCount % 16 == 0) {
                target.hurt(this.damageSources().mobAttack(this), 4.0f);
                Vec3 push = new Vec3(toPlayer.x, 0.35, toPlayer.z).normalize().scale(0.65);
                target.setDeltaMovement(push.x, 0.42, push.z);
                target.hurtMarked = true;
            }
        } else if (this.onGround() && this.tickCount % 45 == 0) {
            // Idle energetic hops around its pen
            double ang = random.nextDouble() * Math.PI * 2.0;
            this.setDeltaMovement(Math.cos(ang) * 0.25, 0.28, Math.sin(ang) * 0.25);
        }

        // Enforce iron chain leash tension!
        if (dist > LEASH_RADIUS) {
            Vec3 pullDir = anchor.subtract(this.position());
            Vec3 horiz = new Vec3(pullDir.x, 0, pullDir.z).normalize();
            this.setPos(anchor.x - horiz.x * LEASH_RADIUS, this.getY(), anchor.z - horiz.z * LEASH_RADIUS);
            this.setDeltaMovement(horiz.x * 0.32, Math.max(0.12, this.getDeltaMovement().y), horiz.z * 0.32);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        BlockPos a = getAnchorPos();
        tag.putInt("AnchorX", a.getX());
        tag.putInt("AnchorY", a.getY());
        tag.putInt("AnchorZ", a.getZ());
        tag.putInt("StakeHits", getStakeHits());
        tag.putBoolean("Freed", isFreed());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorX")) {
            setAnchorPos(new BlockPos(tag.getInt("AnchorX"), tag.getInt("AnchorY"), tag.getInt("AnchorZ")));
        }
        this.entityData.set(DATA_STAKE_HITS, tag.getInt("StakeHits"));
        this.entityData.set(DATA_FREED, tag.getBoolean("Freed"));
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }
}
