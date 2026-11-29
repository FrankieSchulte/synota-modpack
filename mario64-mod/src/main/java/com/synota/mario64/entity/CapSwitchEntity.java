package com.synota.mario64.entity;

import com.synota.mario64.client.sm64.Sm64DynamicCollision;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

/**
 * Authentic 1996 SM64 Cap Switch (bhvCapSwitch / cap_switch_red|green|blue.sm64actor + base)!
 * Stepping or Ground-Pounding on the giant Red/Green/Blue '!' Switch depresses it permanently,
 * solidifying all matching '!' Cap Blocks across every course!
 */
public class CapSwitchEntity extends Entity {
    public static final int COLOR_RED = 0;   // Wing Cap
    public static final int COLOR_GREEN = 1; // Metal Cap
    public static final int COLOR_BLUE = 2;  // Vanish Cap

    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(CapSwitchEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PRESSED =
            SynchedEntityData.defineId(CapSwitchEntity.class, EntityDataSerializers.BOOLEAN);

    public CapSwitchEntity(EntityType<? extends CapSwitchEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void setSwitchColor(int color) {
        this.entityData.set(DATA_COLOR, color);
    }

    public int getSwitchColor() {
        return this.entityData.get(DATA_COLOR);
    }

    public boolean isPressed() {
        return this.entityData.get(DATA_PRESSED);
    }

    public String getActorId() {
        return switch (getSwitchColor()) {
            case COLOR_GREEN -> "cap_switch_green";
            case COLOR_BLUE -> "cap_switch_blue";
            default -> "cap_switch_red";
        };
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_COLOR, COLOR_RED);
        this.entityData.define(DATA_PRESSED, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            final float scaleY = isPressed() ? 0.14f : 1.0f;
            final String colKey = "capswitch_" + this.getId();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    Sm64DynamicCollision.updateActorCollision(
                            colKey, getActorId(), this.position(),
                            0.0f, 0.0f, 0.0f, 1.0f, scaleY, 1.0f
                    )
            );
            return;
        }
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }
        Sm64SavedData data = Sm64SavedData.get(sl);
        boolean already = switch (getSwitchColor()) {
            case COLOR_GREEN -> data.isMetalCapUnlocked();
            case COLOR_BLUE -> data.isVanishCapUnlocked();
            default -> data.isWingCapUnlocked();
        };
        if (already && !isPressed()) {
            this.entityData.set(DATA_PRESSED, true);
        }
        if (isPressed()) {
            return;
        }

        // Stepping directly on top of the giant switch triggers it (just like 1996 bhvCapSwitch!)
        for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(1.2, 1.6, 1.2),
                p -> p.isAlive() && !p.isSpectator())) {
            if (Math.hypot(sp.getX() - this.getX(), sp.getZ() - this.getZ()) <= 1.75
                    && sp.getY() >= this.getY() - 0.5 && sp.getY() <= this.getY() + 2.4) {
                pressSwitch(sl, sp);
                break;
            }
        }
    }

    public void pressSwitch(ServerLevel sl, ServerPlayer player) {
        if (isPressed()) {
            return;
        }
        this.entityData.set(DATA_PRESSED, true);
        Sm64SavedData data = Sm64SavedData.get(sl);
        String name;
        ChatFormatting col;
        switch (getSwitchColor()) {
            case COLOR_GREEN -> {
                data.setMetalCapUnlocked(true);
                name = "Green Metal Cap Switch";
                col = ChatFormatting.GREEN;
            }
            case COLOR_BLUE -> {
                data.setVanishCapUnlocked(true);
                name = "Blue Vanish Cap Switch";
                col = ChatFormatting.AQUA;
            }
            default -> {
                data.setWingCapUnlocked(true);
                name = "Red Wing Cap Switch";
                col = ChatFormatting.RED;
            }
        }
        sl.playSound(null, this.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.MASTER, 1.25f, 1.0f);
        Sm64ParticlePacket.send(sl, Sm64ParticlePacket.STOMP_SMOKE, getX(), getY() + 0.25, getZ(), 10, 1.25f, 1.2f);
        Sm64ParticlePacket.send(sl, Sm64ParticlePacket.SPARKLE, getX(), getY() + 0.9, getZ(), 18, 1.2f, 1.15f, 0xFFE866);
        for (ServerPlayer sp : sl.players()) {
            sp.sendSystemMessage(
                    Component.literal("★ " + name + " activated! All matching '!' Cap Blocks are now solid across every course!")
                            .withStyle(col, ChatFormatting.BOLD)
            );
        }
        Sm64Warper.syncHudToAll(sl);
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        final String colKey = "capswitch_" + this.getId();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Sm64DynamicCollision.removeCollision(colKey));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setSwitchColor(tag.getInt("Color"));
        this.entityData.set(DATA_PRESSED, tag.getBoolean("Pressed"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Color", getSwitchColor());
        tag.putBoolean("Pressed", isPressed());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
