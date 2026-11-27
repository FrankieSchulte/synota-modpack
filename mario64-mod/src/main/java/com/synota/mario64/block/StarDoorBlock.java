package com.synota.mario64.block;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64SavedData;
import com.synota.mario64.dimension.Sm64Stars;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

public class StarDoorBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public StarDoorBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(4.0f, 12.0f)
                .sound(SoundType.WOOD));
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, pos, ModSounds.STAR_DOOR_CHIME.get(), SoundSource.BLOCKS, 0.8f, 1.0f);
            int stars = Sm64Dimension.isMushroomKingdom(serverLevel)
                    ? Sm64SavedData.get(serverLevel).getPlayerStars(sp.getUUID()).size()
                    : 0;
            if (stars >= Sm64Stars.TOTAL_STARS) {
                sp.displayClientMessage(
                        Component.literal("★ All 6 Power Stars collected! You are a true Mushroom Kingdom Champion!")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        true
                );
            } else {
                sp.displayClientMessage(
                        Component.literal("★ A mystical Star Door! Power Stars collected: " + stars + " / " + Sm64Stars.TOTAL_STARS)
                                .withStyle(ChatFormatting.GOLD),
                        true
                );
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
