package com.synota.mario64.block;

import com.synota.mario64.entity.CoinEntity;
import com.synota.mario64.network.Sm64ActSelectPacket;
import com.synota.mario64.network.Sm64Network;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModEntities;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Classic SM64 Yellow & Red '!' Blocks!
 * Punch, right-click, or Ground-Pound to burst out collectible Yellow Coins (or Wing/Speed boost for Red '!' Blocks!).
 * Automatically regenerates after 30 seconds or on /sm64 reset_course.
 */
public class ExclamationBlock extends Block {
    public static final BooleanProperty RED = BooleanProperty.create("red");
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public ExclamationBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .strength(2.0f, 6.0f)
                .sound(SoundType.WOOD)
                .lightLevel(s -> s.getValue(ACTIVE) ? 6 : 1)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(RED, false).setValue(ACTIVE, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RED, ACTIVE);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void attack(BlockState state, Level level, BlockPos pos, Player player) {
        triggerBox(level, pos, state, player);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (triggerBox(level, pos, state, player)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    public static boolean triggerBox(Level level, BlockPos pos, BlockState state, Player player) {
        if (!(state.getBlock() instanceof ExclamationBlock) || !state.getValue(ACTIVE)) {
            return false;
        }
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return true;
        }

        boolean isRed = state.getValue(RED);
        if (isRed) {
            com.synota.mario64.dimension.Sm64StageRegistry.StageDef stage =
                    com.synota.mario64.dimension.Sm64StageRegistry.detectStage(pos.getX(), pos.getZ());
            com.synota.mario64.dimension.Sm64SavedData data =
                    com.synota.mario64.dimension.Sm64SavedData.get(serverLevel);
            if (!"totwc".equals(stage.id()) && !data.isWingCapUnlocked()) {
                if (player != null) {
                    player.displayClientMessage(
                            Component.literal("This Red '!' Block is locked! Look up on the Lobby Sun Carpet to press the Red Wing Cap Switch first!")
                                    .withStyle(ChatFormatting.RED),
                            true
                    );
                }
                return false;
            }
        }
        serverLevel.setBlock(pos, state.setValue(ACTIVE, false), Block.UPDATE_ALL);
        serverLevel.scheduleTick(pos, state.getBlock(), 600); // Regenerates in 30 seconds

        serverLevel.playSound(null, pos, ModSounds.GROUND_POUND_THUD.get(), SoundSource.BLOCKS, 0.85f, 1.3f);
        Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.WALK_SMOKE,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.55f, 0.95f);
        Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.SPARKLE,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.65f, 1.0f, isRed ? 0xFF6666 : 0xFFE866);

        // Pop 3 collectible Yellow Coins out in a playful fountain!
        int coins = isRed ? 5 : 3;
        for (int i = 0; i < coins; i++) {
            double ang = (Math.PI * 2.0 * i) / coins;
            CoinEntity coin = ModEntities.YELLOW_COIN.get().create(serverLevel);
            if (coin != null) {
                coin.moveTo(
                        pos.getX() + 0.5 + Math.cos(ang) * 0.9,
                        pos.getY() + 1.15,
                        pos.getZ() + 0.5 + Math.sin(ang) * 0.9,
                        0.0f, 0.0f
                );
                coin.setDeltaMovement(Math.cos(ang) * 0.14, 0.34, Math.sin(ang) * 0.14);
                serverLevel.addFreshEntity(coin);
            }
        }

        if (isRed && player != null) {
            // Authentic 1996 SM64 Red ! Block -> real libsm64 Wing Cap flight + fallback glide!
            if (player instanceof ServerPlayer sp) {
                Sm64Network.sendToPlayer(sp, new Sm64ActSelectPacket(Sm64ActSelectPacket.S2C_ACTIVATE_WING_CAP, 0));
            }
            player.addEffect(new MobEffectInstance(MobEffects.JUMP, 360, 1, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 360, 0, false, true));
            player.displayClientMessage(
                    Component.literal("★ Wing Cap Activated! Triple Jump or launch from a Cannon to fly through the 5 Sky Rings!")
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    true
            );
        }
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) {
            level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
            Sm64ParticlePacket.send(level, Sm64ParticlePacket.SPARKLE,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.5f, 0.85f, 0xFFE866);
        }
    }
}
