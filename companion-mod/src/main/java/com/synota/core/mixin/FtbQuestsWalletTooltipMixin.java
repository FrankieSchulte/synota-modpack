package com.synota.core.mixin;

import com.synota.core.client.ClientProgressState;
import com.synota.core.economy.TerrariaCoinHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * Client-only tooltip enhancement for FTB Quests Market coin tasks: tells players that clicking Submit
 * pays automatically from their equipped/carried Lightman's Currency Wallet (with automatic 100:1 change)
 * and displays their live synced carried coin balance.
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbquests.quest.task.ItemTask", remap = false)
public abstract class FtbQuestsWalletTooltipMixin {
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

    @Unique
    private static volatile boolean synota$tooltipReflectInit = false;
    @Unique
    private static Method synota$tooltipAdd;
    @Unique
    private static Method synota$teamIsCompleted;
    @Unique
    private static Method synota$teamGetProgress;

    @Inject(
            method = "addMouseOverText(Ldev/ftb/mods/ftblibrary/util/TooltipList;Ldev/ftb/mods/ftbquests/quest/TeamData;)V",
            at = @At("TAIL"),
            require = 0
    )
    private void synota$addWalletPaymentTooltip(@Coerce Object tooltipList, @Coerce Object teamData, CallbackInfo ci) {
        if (!this.consumesResources() || this.isTaskScreenOnly() || this.isOnlyFromCrafting()) return;
        if (this.itemStack == null || this.itemStack.isEmpty()) return;
        if (!TerrariaCoinHelper.isCoreTerrariaCoin(this.itemStack)) return;

        synota$ensureTooltipReflection(tooltipList.getClass(), teamData.getClass(), this.getClass());
        if (synota$tooltipAdd == null || synota$teamIsCompleted == null || synota$teamGetProgress == null) return;

        try {
            if (Boolean.TRUE.equals(synota$teamIsCompleted.invoke(teamData, this))) return;

            long progress = ((Number) synota$teamGetProgress.invoke(teamData, this)).longValue();
            long remaining = Math.max(0L, this.getMaxProgress() - progress);
            if (remaining <= 0L) return;

            long unitCopper = TerrariaCoinHelper.getUnitCopperValue(this.itemStack);
            long neededCopper = Math.multiplyExact(remaining, unitCopper);
            long carriedCopper = ClientProgressState.getCarriedCopper();
            boolean canAfford = carriedCopper >= neededCopper;

            synota$tooltipAdd.invoke(
                    tooltipList,
                    Component.literal("✦ Pays directly from Wallet & Inventory (auto-change)")
                            .withStyle(ChatFormatting.GOLD)
            );
            synota$tooltipAdd.invoke(
                    tooltipList,
                    Component.literal("  Your Balance: ")
                            .withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(TerrariaCoinHelper.formatTerrariaCoins(carriedCopper))
                                    .withStyle(canAfford ? ChatFormatting.GREEN : ChatFormatting.RED))
            );
        } catch (Throwable ignored) {
        }
    }

    @Unique
    private static void synota$ensureTooltipReflection(Class<?> tooltipCls, Class<?> teamDataCls, Class<?> taskCls) {
        if (synota$tooltipReflectInit) return;
        synchronized (FtbQuestsWalletTooltipMixin.class) {
            if (synota$tooltipReflectInit) return;
            try {
                synota$tooltipAdd = tooltipCls.getMethod("add", Component.class);
            } catch (Throwable ignored) {
            }
            for (Method m : teamDataCls.getMethods()) {
                if ("isCompleted".equals(m.getName()) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isAssignableFrom(taskCls)) {
                    synota$teamIsCompleted = m;
                } else if ("getProgress".equals(m.getName()) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isAssignableFrom(taskCls)) {
                    synota$teamGetProgress = m;
                }
            }
            synota$tooltipReflectInit = true;
        }
    }
}
