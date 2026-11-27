package com.synota.mario64.entity;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.StarCollectedPacket;
import com.synota.mario64.registry.ModItems;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Spinning golden 5-point 3D SM64 Power Star!
 * Persists for co-op multiplayer friends (renders translucent ghost-blue to players who already collected it!).
 */
public class PowerStarEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_STAR_ID =
            SynchedEntityData.defineId(PowerStarEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_STAR_TITLE =
            SynchedEntityData.defineId(PowerStarEntity.class, EntityDataSerializers.STRING);

    private final Map<UUID, Long> touchCooldowns = new HashMap<>();

    public PowerStarEntity(EntityType<? extends PowerStarEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configure(Sm64Stars star) {
        this.entityData.set(DATA_STAR_ID, star.id);
        this.entityData.set(DATA_STAR_TITLE, star.title);
        this.setCustomName(Component.literal("★ " + star.title).withStyle(ChatFormatting.GOLD));
        this.setCustomNameVisible(true);
    }

    public String getStarId() {
        return this.entityData.get(DATA_STAR_ID);
    }

    public String getStarTitle() {
        String t = this.entityData.get(DATA_STAR_TITLE);
        return t.isEmpty() ? "Power Star" : t;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STAR_ID, Sm64Stars.KING_BOBOMB_SUMMIT.id);
        this.entityData.define(DATA_STAR_TITLE, Sm64Stars.KING_BOBOMB_SUMMIT.title);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.tickCount % 5 == 0) {
                this.level().addParticle(
                        ParticleTypes.END_ROD,
                        this.getX() + (this.random.nextDouble() - 0.5) * 0.9,
                        this.getY() + 0.55 + (this.random.nextDouble() - 0.5) * 0.7,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 0.9,
                        0.0, 0.03, 0.0
                );
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        long now = serverLevel.getGameTime();
        for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(0.85))) {
            long last = touchCooldowns.getOrDefault(player.getUUID(), -999L);
            if (now - last < 120L) {
                continue;
            }
            touchCooldowns.put(player.getUUID(), now);
            onCollectedBy(serverLevel, player);
        }
    }

    private void onCollectedBy(ServerLevel level, ServerPlayer player) {
        String starId = getStarId();
        String title = getStarTitle();

        Sm64SavedData data = Sm64SavedData.get(level);
        boolean isNew = data.grantStar(player.getUUID(), starId);
        Set<String> stars = data.getPlayerStars(player.getUUID());

        // Award keepsake Power Star Trophy on first collection!
        if (isNew) {
            ItemStack trophy = new ItemStack(ModItems.POWER_STAR_TROPHY.get());
            trophy.setHoverName(Component.literal("★ Power Star: " + title).withStyle(ChatFormatting.GOLD));
            if (!player.getInventory().add(trophy)) {
                player.drop(trophy, false);
            }
        } else {
            // Re-grabbing an already-collected star still grants a cheerful coin bonus!
            data.addCoins(player.getUUID(), 5);
        }

        // Play celebratory fanfare & golden sparkle eruption
        level.playSound(null, this.blockPosition(), ModSounds.STAR_FANFARE.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        level.sendParticles(
                ParticleTypes.TOTEM_OF_UNDYING,
                this.getX(), this.getY() + 0.6, this.getZ(),
                48, 0.7, 0.7, 0.7, 0.22
        );
        level.sendParticles(
                ParticleTypes.END_ROD,
                this.getX(), this.getY() + 0.6, this.getZ(),
                26, 0.6, 0.6, 0.6, 0.12
        );

        // Trigger authentic Star Dance + Banner for collector AND broadcast server-wide shared Star count!
        boolean exitsCourse = Sm64Stars.byId(starId).map(s -> s.exitsCourse).orElse(true);
        Sm64Network.sendToPlayer(player, new StarCollectedPacket(title, isNew, exitsCourse, stars));
        Sm64Warper.syncHudToAll(level);

        if (isNew) {
            Component announcement = Component.literal("★ " + player.getGameProfile().getName() + " got a Power Star: ")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal(title).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(" (Server Stars: ★ × " + stars.size() + "/" + Sm64Stars.TOTAL_STARS + ")")
                            .withStyle(ChatFormatting.WHITE));
            if (level.getServer() != null) {
                for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
                    sp.sendSystemMessage(announcement);
                }
            }
            if (stars.size() == Sm64Stars.TOTAL_STARS && level.getServer() != null) {
                Component allMsg = Component.literal("★ CONGRATULATIONS! The server collected ALL " + Sm64Stars.TOTAL_STARS + " Power Stars! ★")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
                for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
                    sp.sendSystemMessage(allMsg);
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("StarId")) {
            this.entityData.set(DATA_STAR_ID, tag.getString("StarId"));
        }
        if (tag.contains("StarTitle")) {
            this.entityData.set(DATA_STAR_TITLE, tag.getString("StarTitle"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("StarId", getStarId());
        tag.putString("StarTitle", getStarTitle());
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
