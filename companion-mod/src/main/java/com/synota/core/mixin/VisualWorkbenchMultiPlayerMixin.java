package com.synota.core.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;

/**
 * Allows unlimited players to use any placed Visual Workbench crafting table simultaneously with
 * independent per-player crafting grids, without breaking existing world blocks or losing items
 * that may already be sitting on top of previously placed tables.
 *
 * <p>If a legacy {@code CraftingTableBlockEntity} still contains items, the first player opens the
 * legacy shared view to retrieve them while any concurrent second player receives a clean
 * per-player {@link CraftingMenu}. Once empty, every player receives an independent
 * {@link CraftingMenu} compatible with FastWorkbench, Polymorph, and JEI.
 */
@Pseudo
@Mixin(targets = "fuzs.visualworkbench.world.level.block.CraftingTableWithInventoryBlock", remap = false)
public abstract class VisualWorkbenchMultiPlayerMixin {
    @Unique
    private static final Component SYNOTA$CRAFTING_TITLE = Component.translatable("container.crafting");
    @Unique
    private static volatile Field synota$visualMenuBlockEntityField;
    @Unique
    private static volatile boolean synota$fieldLookupDone = false;

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void synota$openPerPlayerCraftingMenu(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (level.isClientSide) {
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof Container container)) {
            return;
        }

        // Preserve access to any leftover items stored in a legacy Visual Workbench table
        // unless another player already has that legacy menu open right now.
        if (!container.isEmpty() && !synota$isOpenedByAnotherPlayer(level, player, be)) {
            return;
        }

        ContainerLevelAccess access = ContainerLevelAccess.create(level, pos);
        player.openMenu(new SimpleMenuProvider(
                (syncId, inv, p) -> new CraftingMenu(syncId, inv, access) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return Container.stillValidBlockEntity(be, viewer);
                    }
                },
                SYNOTA$CRAFTING_TITLE
        ));
        player.awardStat(Stats.INTERACT_WITH_CRAFTING_TABLE);
        cir.setReturnValue(InteractionResult.CONSUME);
    }

    @Unique
    private static boolean synota$isOpenedByAnotherPlayer(Level level, Player currentPlayer, BlockEntity targetBe) {
        for (Player other : level.players()) {
            if (other == currentPlayer || other.containerMenu == null) {
                continue;
            }
            if (!"fuzs.visualworkbench.world.inventory.VisualCraftingMenu".equals(other.containerMenu.getClass().getName())) {
                continue;
            }
            Field f = synota$getBlockEntityField(other.containerMenu.getClass());
            if (f != null) {
                try {
                    if (f.get(other.containerMenu) == targetBe) {
                        return true;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return false;
    }

    @Unique
    private static Field synota$getBlockEntityField(Class<?> menuClass) {
        if (!synota$fieldLookupDone) {
            synota$fieldLookupDone = true;
            try {
                Field f = menuClass.getDeclaredField("blockEntity");
                f.setAccessible(true);
                synota$visualMenuBlockEntityField = f;
            } catch (Throwable ignored) {
                synota$visualMenuBlockEntityField = null;
            }
        }
        return synota$visualMenuBlockEntityField;
    }
}
