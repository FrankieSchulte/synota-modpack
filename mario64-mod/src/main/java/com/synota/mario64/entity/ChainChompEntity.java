package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.compat.Retro64Bridge;
import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.List;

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
    private boolean gateSmashed = false;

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

    /** Exact 1996 world position of Chain Chomp's 3D ground-poundable wooden post, sinking -0.58 blocks per hit! */
    public Vec3 getWoodenPostPos() {
        double sink = Math.min(3, getStakeHits()) * 0.58;
        return Sm64Dimension.CHAIN_CHOMP_POST_POS.subtract(0.0, sink, 0.0);
    }

    public boolean onStakeGroundPounded(ServerLevel level, ServerPlayer player) {
        if (isFreed()) {
            return false;
        }
        int hits = getStakeHits() + 1;
        this.entityData.set(DATA_STAKE_HITS, hits);

        Vec3 postPos = getWoodenPostPos();
        BlockPos base = BlockPos.containing(postPos);
        level.playSound(null, base, ModSounds.GROUND_POUND_THUD.get(), SoundSource.BLOCKS, 1.1f, 0.85f + hits * 0.12f);
        Sm64ParticlePacket.send(level, Sm64ParticlePacket.STOMP_SMOKE, postPos.x, postPos.y + 0.4, postPos.z, 8, 1.0f, 1.0f);

        if (hits < 3) {
            player.displayClientMessage(
                    Component.literal("Wooden Post pounded down! (" + hits + " / 3 Ground Pounds)")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    true
            );
            return true;
        }

        // 3rd Ground Pound: Authentic 1996 Chain Chomp Freed Cutscene!
        this.entityData.set(DATA_FREED, true);
        this.gateSmashed = false;
        this.freedTicks = 0;
        Sm64SavedData.get(level).setChainChompFreed(true);

        // Broadcast Chain Chomp Freed cutscene camera lock to all nearby players in Course 1!
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(this) < 48.0 * 48.0) {
                Sm64Network.sendToPlayer(sp, new Sm64ActSelectPacket(Sm64ActSelectPacket.S2C_PLAY_CHAIN_CHOMP_CUTSCENE, 0));
            }
        }

        level.playSound(null, this.blockPosition(), ModSounds.CHOMP_BARK.get(), SoundSource.HOSTILE, 1.25f, 1.2f);
        // Ensure Star #2 exists behind the gate (in case it wasn't spawned yet!)
        Vec3 starPos = Sm64Dimension.CHAIN_CHOMP_STAR_POS;
        List<PowerStarEntity> existingStars = level.getEntitiesOfClass(PowerStarEntity.class,
                new AABB(starPos.x - 2, starPos.y - 2, starPos.z - 2, starPos.x + 2, starPos.y + 2, starPos.z + 2));
        if (existingStars.isEmpty()) {
            PowerStarEntity star = ModEntities.POWER_STAR.get().create(level);
            if (star != null) {
                star.configure(Sm64Stars.CHAIN_CHOMP_FREED);
                star.moveTo(starPos.x, starPos.y, starPos.z, 0.0f, 0.0f);
                level.addFreshEntity(star);
            }
        }

        // Initial triumphant hop toward the Iron Gate!
        Vec3 toGate = Sm64Dimension.CHAIN_CHOMP_GATE_POS.subtract(this.position());
        Vec3 dir = new Vec3(toGate.x, 0.0, toGate.z).normalize();
        this.setDeltaMovement(dir.x * 0.42, 0.56, dir.z * 0.42);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            // Update live sinking N64 collision for the authentic 3D poundable_pole.sm64actor (scale 0.50f)!
            final String postKey = "chomp_post_" + this.getId();
            final Vec3 postPos = getWoodenPostPos();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    Sm64DynamicCollision.updateActorCollision(postKey, "poundable_pole", postPos, 0.0f, 0.0f, 0.0f, 0.5f, 0.5f, 0.5f));
            return;
        }

        // Animate rhythmic snapping jaws
        float jaw = (float) (0.28 + 0.28 * Math.abs(Math.sin(this.tickCount * 0.28)));
        this.entityData.set(DATA_JAW_OPEN, jaw);

        if (isFreed()) {
            freedTicks++;
            Vec3 gatePos = Sm64Dimension.CHAIN_CHOMP_GATE_POS;
            if (!gateSmashed) {
                // Phase 1: Lunge directly toward Chain Chomp's Iron Gate & SMASH straight through it!
                Vec3 toGate = gatePos.subtract(this.position());
                float yaw = (float) (Math.atan2(toGate.z, toGate.x) * (180.0 / Math.PI)) - 90.0f;
                this.setYRot(yaw);
                this.yBodyRot = yaw;
                this.yHeadRot = yaw;

                if (this.onGround() && freedTicks < 42) {
                    Vec3 dir = new Vec3(toGate.x, 0.0, toGate.z).normalize();
                    this.setDeltaMovement(dir.x * 0.68, 0.48, dir.z * 0.68);
                    this.level().playSound(null, this.blockPosition(), ModSounds.CHOMP_BARK.get(), SoundSource.HOSTILE, 0.95f, 1.15f);
                }

                double distGate = Math.hypot(toGate.x, toGate.z);
                if (distGate < 3.6 || freedTicks >= 34) {
                    gateSmashed = true;
                    if (this.level() instanceof ServerLevel sl) {
                        List<ChainChompGateEntity> gates = sl.getEntitiesOfClass(ChainChompGateEntity.class,
                                new AABB(gatePos.x - 8, gatePos.y - 6, gatePos.z - 8, gatePos.x + 8, gatePos.y + 8, gatePos.z + 8));
                        for (ChainChompGateEntity g : gates) {
                            g.smash(sl);
                        }
                        sl.playSound(null, BlockPos.containing(gatePos), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.25f, 1.0f);
                    }
                    // Dramatic bounce back & joyful leap away into the mountain sky!
                    this.setDeltaMovement(0.35, 0.72, -0.52);
                }
            } else {
                // Phase 2: Bound away toward (3288, -1770) just like real chain_chomp.inc.c!
                if (this.onGround() && freedTicks < 78) {
                    this.setDeltaMovement(0.45, 0.62, -0.58);
                    this.level().playSound(null, this.blockPosition(), ModSounds.CHOMP_BARK.get(), SoundSource.HOSTILE, 0.85f, 1.25f);
                }
                if (freedTicks > 84) {
                    if (this.level() instanceof ServerLevel sl) {
                        Sm64ParticlePacket.send(sl, Sm64ParticlePacket.WALK_SMOKE, getX(), getY() + 1.0, getZ(), 10, 1.1f, 1.4f);
                    }
                    this.discard();
                }
            }
            return;
        }

        Vec3 anchor = Sm64Dimension.CHAIN_CHOMP_POST_POS.add(0.0, 0.9, 0.0);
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
    public void onClientRemoval() {
        super.onClientRemoval();
        final String postKey = "chomp_post_" + this.getId();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(postKey));
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }
}
