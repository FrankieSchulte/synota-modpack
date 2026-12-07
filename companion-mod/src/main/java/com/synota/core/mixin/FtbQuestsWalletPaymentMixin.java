package com.synota.core.mixin;

import com.synota.core.economy.QuestMarketWalletPayment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enables FTB Quests Market coin trades ({@code consume_items: true} Terraria coin tasks) to
 * automatically deduct payment from the player's equipped/carried Lightman's Currency Wallet(s)
 * and loose inventory coins with exact 100:1 change.
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.quest.task.ItemTask", remap = false)
public abstract class FtbQuestsWalletPaymentMixin {
    @Shadow
    private ItemStack itemStack;

    @Shadow
    public abstract boolean consumesResources();

    @Shadow
    public abstract boolean isTaskScreenOnly();

    @Shadow
    public abstract boolean isOnlyFromCrafting();

    @Shadow
    public abstract long getMaxProgress();

    @Inject(
            method = "submitTask(Ldev/ftb/mods/ftbquests/quest/TeamData;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$submitCoinTaskFromWallet(
            @Coerce Object teamData,
            ServerPlayer player,
            ItemStack craftedItem,
            CallbackInfo ci
    ) {
        if (QuestMarketWalletPayment.tryHandleCoinTaskSubmit(
                this,
                teamData,
                player,
                craftedItem,
                this.itemStack,
                this.getMaxProgress(),
                this.consumesResources(),
                this.isTaskScreenOnly(),
                this.isOnlyFromCrafting()
        )) {
            ci.cancel();
        }
    }
}
