package com.synota.mario64.block;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.dimension.Sm64Warper;
import com.synota.mario64.network.Sm64TransitionPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Classic Suspicious Green Warp Pipe (Overworld -> Peach's Castle Courtyard)
 * and Return Warp Pipe (Courtyard -> Overworld, Course 1 -> Peach's Castle Lobby).
 * Triggered by sneaking while standing on top of the pipe!
 */
public class WarpPipeBlock extends Block {
    private final boolean isReturnPipe;

    public WarpPipeBlock(boolean isReturnPipe) {
        super(BlockBehaviour.Properties.of()
                .mapColor(isReturnPipe ? MapColor.GOLD : MapColor.EMERALD)
                .strength(3.0f, 6.0f)
                .sound(SoundType.METAL)
                .noOcclusion());
        this.isReturnPipe = isReturnPipe;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        if (player.isShiftKeyDown()) {
            if (isReturnPipe) {
                if (Sm64Dimension.isMushroomKingdom(level)) {
                    Sm64Dimension.Zone zone = Sm64Dimension.detectZone(player.getX(), player.getZ());
                    if (zone == Sm64Dimension.Zone.BOBOMB) {
                        Sm64Warper.warpToLobbyNearPainting(player, Sm64TransitionPacket.PIPE_CIRCLE);
                    } else {
                        Sm64Warper.warpBackToOverworld(player);
                    }
                } else {
                    Sm64Warper.warpBackToOverworld(player);
                }
            } else {
                // Green Warp Pipe: sends players into Peach's Castle Courtyard!
                if (!Sm64Dimension.isMushroomKingdom(level)) {
                    Sm64Warper.warpToZone(player, Sm64Dimension.Zone.COURTYARD, Sm64TransitionPacket.PIPE_CIRCLE);
                } else {
                    // Already inside Courtyard arrival pipe -> friendly hint
                    if (player.tickCount % 40 == 0) {
                        player.displayClientMessage(
                                Component.literal("Use the Gold-Rimmed Return Pipe nearby to go back to the Overworld!")
                                        .withStyle(ChatFormatting.YELLOW),
                                true
                        );
                    }
                }
            }
        } else if (player.tickCount % 45 == 0) {
            String hint = isReturnPipe
                    ? (Sm64Dimension.isMushroomKingdom(level) && Sm64Dimension.detectZone(player.getX(), player.getZ()) == Sm64Dimension.Zone.BOBOMB
                        ? "Hold SNEAK on pipe to return to Peach's Castle Lobby!"
                        : "Hold SNEAK on pipe to return safely to the Overworld!")
                    : (!Sm64Dimension.isMushroomKingdom(level)
                        ? "A suspicious green pipe... Hold SNEAK to slide down!"
                        : "Welcome to Peach's Castle Grounds!");
            player.displayClientMessage(Component.literal(hint).withStyle(ChatFormatting.GREEN), true);
        }
    }
}
