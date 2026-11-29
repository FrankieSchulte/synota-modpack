package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Authentic 1996 SM64 Koopa the Quick!
 * Right-click (or punch) him near the starting meadow of Course 1 to race up all 36 exact 1996
 * bob_seg7_trajectory_koopa waypoints to the Summit Flag! Beat him to win the Power Star!
 */
public class KoopaQuickEntity extends PathfinderMob {
    public static final int STATE_WAITING = 0;
    public static final int STATE_COUNTDOWN = 1;
    public static final int STATE_RACING = 2;
    public static final int STATE_PLAYER_WON = 3;
    public static final int STATE_KOOPA_WON = 4;

    private static final EntityDataAccessor<Integer> DATA_RACE_STATE =
            SynchedEntityData.defineId(KoopaQuickEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_ID =
            SynchedEntityData.defineId(KoopaQuickEntity.class, EntityDataSerializers.INT);

    // Exact 36 waypoints from sm64-master/levels/bob/areas/1/trajectory.inc.c (bob_seg7_trajectory_koopa)!
    private static final int[][] RAW_WAYPOINTS = new int[][]{
            {-2220, 204, 5520}, {-2020, 204, 5820}, {760, 765, 5680}, {1920, 768, 5040},
            {2000, 768, 4360}, {1240, 768, 3600}, {-280, 768, 2720}, {-1680, 768, 1840},
            {-2280, 0, 1800}, {-2720, 0, 1120}, {-2520, 0, 480}, {-1720, 0, 120},
            {560, 630, -840}, {2700, 1571, -1500}, {4520, 1830, -2600}, {6240, 1943, -3500},
            {6380, 2066, -6180}, {4000, 2390, -7720}, {-120, 2608, -5515}, {-180, 2641, -4860},
            {580, 2769, -3380}, {1670, 2867, -2580}, {2216, 2900, -2126}, {3167, 2965, -1870},
            {4069, 3050, -2487}, {4880, 3037, -3416}, {5020, 3181, -5760}, {4660, 3354, -6300},
            {3940, 3514, -6800}, {3200, 3619, -6850}, {1290, 3768, -5793}, {1150, 3900, -3670},
            {2980, 4046, -2930}, {4334, 4186, -3680}, {4180, 4242, -4220}, {3660, 4242, -4380}
    };

    private static final Vec3[] WAYPOINTS = buildWaypoints();

    private static Vec3[] buildWaypoints() {
        Vec3[] out = new Vec3[RAW_WAYPOINTS.length];
        for (int i = 0; i < RAW_WAYPOINTS.length; i++) {
            out[i] = Sm64Dimension.fromSm64(Sm64Dimension.ORIGIN_BOBOMB, RAW_WAYPOINTS[i][0], RAW_WAYPOINTS[i][1], RAW_WAYPOINTS[i][2]);
        }
        return out;
    }

    private int waypointIdx = 0;
    private int stateTimer = 0;
    private boolean playerReachedFlagFirst = false;
    private boolean winnerStarSpawned = false;

    public KoopaQuickEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.noPhysics = true;
        this.setCustomName(Component.literal("Koopa the Quick").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_RACE_STATE, STATE_WAITING);
        this.entityData.define(DATA_ANIM_ID, 7); // 7 = idle standing
    }

    public int getRaceState() {
        return this.entityData.get(DATA_RACE_STATE);
    }

    public int getAnimId() {
        return this.entityData.get(DATA_ANIM_ID);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && source.getEntity() instanceof ServerPlayer sp) {
            tryStartRace(sp);
        }
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && player instanceof ServerPlayer sp) {
            tryStartRace(sp);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    public void tryStartRace(ServerPlayer challenger) {
        int st = getRaceState();
        if (st == STATE_WAITING) {
            this.entityData.set(DATA_RACE_STATE, STATE_COUNTDOWN);
            this.entityData.set(DATA_ANIM_ID, 7);
            this.stateTimer = 60; // 3-second countdown!
            this.waypointIdx = 0;
            this.playerReachedFlagFirst = false;
            broadcastCourseMsg(Component.literal("Koopa the Quick: \"Hey Mario! Race you to the flag at the top of the mountain!\"")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        } else if (st == STATE_PLAYER_WON || st == STATE_KOOPA_WON) {
            resetToStart();
            challenger.displayClientMessage(Component.literal("Koopa the Quick jogged back to the starting line for a rematch!")
                    .withStyle(ChatFormatting.GREEN), true);
        }
    }

    private void resetToStart() {
        Vec3 start = Sm64Dimension.KOOPA_START_POS;
        this.setPos(start.x, start.y, start.z);
        this.setYRot(-135.0f);
        this.yBodyRot = -135.0f;
        this.waypointIdx = 0;
        this.stateTimer = 0;
        this.playerReachedFlagFirst = false;
        this.entityData.set(DATA_RACE_STATE, STATE_WAITING);
        this.entityData.set(DATA_ANIM_ID, 7);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !(this.level() instanceof ServerLevel sl)) {
            return;
        }

        int st = getRaceState();
        switch (st) {
            case STATE_WAITING -> {
                Player nearest = sl.getNearestPlayer(this, 10.0);
                if (nearest != null) {
                    faceToward(nearest.position());
                }
                this.entityData.set(DATA_ANIM_ID, 7);
            }
            case STATE_COUNTDOWN -> {
                stateTimer--;
                if (stateTimer == 40) {
                    sl.playSound(null, this.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.NEUTRAL, 1.0f, 1.0f);
                    broadcastActionBar(Component.literal("READY...").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
                } else if (stateTimer == 20) {
                    sl.playSound(null, this.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.NEUTRAL, 1.0f, 1.25f);
                    broadcastActionBar(Component.literal("SET...").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                } else if (stateTimer <= 0) {
                    sl.playSound(null, this.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.NEUTRAL, 1.2f, 1.75f);
                    broadcastActionBar(Component.literal("GO!! Race to the Summit Flag!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                    this.entityData.set(DATA_RACE_STATE, STATE_RACING);
                    this.entityData.set(DATA_ANIM_ID, 9); // 9 = running!
                }
            }
            case STATE_RACING -> {
                // Check if any fair-play player reaches the Summit Flag before Koopa!
                Vec3 flag = Sm64Dimension.KOOPA_FLAG_POS;
                if (!playerReachedFlagFirst) {
                    for (ServerPlayer sp : sl.players()) {
                        if (sp.isCreative() || sp.isSpectator() || sp.getAbilities().flying) {
                            continue;
                        }
                        if (sp.position().distanceToSqr(flag) < 16.0) {
                            playerReachedFlagFirst = true;
                            broadcastCourseMsg(Component.literal("★ " + sp.getGameProfile().getName() + " reached the Summit Flag FIRST! Waiting for Koopa the Quick...")
                                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                            break;
                        }
                    }
                }

                // Sprint smoothly along the 36 exact 1996 trajectory waypoints!
                if (waypointIdx < WAYPOINTS.length) {
                    Vec3 target = WAYPOINTS[waypointIdx];
                    Vec3 delta = target.subtract(this.position());
                    double dist = delta.length();
                    // Tuned to be brisk & exciting (~5.8 blocks/sec -> ~40s up the mountain, beatable by good Mario movement!)
                    double speed = 0.29;
                    if (dist <= speed + 0.15) {
                        this.setPos(target.x, target.y, target.z);
                        waypointIdx++;
                    } else {
                        Vec3 step = delta.normalize().scale(speed);
                        this.setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
                        faceToward(target);
                    }
                    if (this.tickCount % 6 == 0) {
                        Sm64ParticlePacket.send(sl, Sm64ParticlePacket.WALK_SMOKE, getX(), getY() + 0.1, getZ(), 2, 0.35f, 0.7f);
                    }
                } else {
                    // Reached Summit Flag!
                    if (playerReachedFlagFirst) {
                        this.entityData.set(DATA_RACE_STATE, STATE_PLAYER_WON);
                        this.entityData.set(DATA_ANIM_ID, 7);
                        this.stateTimer = 240;
                        broadcastCourseMsg(Component.literal("Koopa the Quick: \"Whoa! You beat me fair and square! Take this Power Star!\"")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                        Sm64SavedData data = Sm64SavedData.get(sl);
                        if (!winnerStarSpawned && !data.isKoopaStarSpawned()) {
                            winnerStarSpawned = true;
                            data.setKoopaStarSpawned(true);
                            Vec3 spPos = Sm64Dimension.KOOPA_STAR_POS;
                            PowerStarEntity star = ModEntities.POWER_STAR.get().create(sl);
                            if (star != null) {
                                star.configure(Sm64Stars.FOOTRACE_WITH_KOOPA);
                                star.moveTo(spPos.x, spPos.y, spPos.z, 0.0f, 0.0f);
                                sl.addFreshEntity(star);
                                sl.playSound(null, star.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.25f, 1.0f);
                                Sm64ParticlePacket.send(sl, Sm64ParticlePacket.SPARKLE, spPos.x, spPos.y + 0.5, spPos.z, 14, 0.85f, 1.15f, 0xFFE866);
                            }
                        }
                    } else {
                        this.entityData.set(DATA_RACE_STATE, STATE_KOOPA_WON);
                        this.entityData.set(DATA_ANIM_ID, 12); // victory dance!
                        this.stateTimer = 140;
                        broadcastCourseMsg(Component.literal("Koopa the Quick: \"Ha! Too slow, Mario! Talk to me at the bottom for a rematch!\"")
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                    }
                }
            }
            case STATE_PLAYER_WON, STATE_KOOPA_WON -> {
                stateTimer--;
                if (stateTimer <= 0) {
                    resetToStart();
                }
            }
        }
    }

    private void faceToward(Vec3 target) {
        double dx = target.x - this.getX();
        double dz = target.z - this.getZ();
        if (dx * dx + dz * dz > 1e-4) {
            float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
            this.setYRot(yaw);
            this.yBodyRot = yaw;
            this.yHeadRot = yaw;
        }
    }

    private void broadcastCourseMsg(Component msg) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        for (ServerPlayer sp : sl.players()) {
            if (Sm64Dimension.detectZone(sp.getX(), sp.getZ()) == Sm64Dimension.Zone.BOBOMB) {
                sp.sendSystemMessage(msg);
            }
        }
    }

    private void broadcastActionBar(Component msg) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        for (ServerPlayer sp : sl.players()) {
            if (Sm64Dimension.detectZone(sp.getX(), sp.getZ()) == Sm64Dimension.Zone.BOBOMB) {
                sp.displayClientMessage(msg, true);
            }
        }
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distSq) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("StarSpawned", winnerStarSpawned);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        winnerStarSpawned = tag.getBoolean("StarSpawned");
    }
}
