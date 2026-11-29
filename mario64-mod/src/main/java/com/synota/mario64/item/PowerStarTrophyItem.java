package com.synota.mario64.item;

import com.synota.mario64.dimension.Sm64Dimension;
import com.synota.mario64.network.Sm64ParticlePacket;
import com.synota.mario64.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Keepsake golden Power Star Trophy awarded upon collecting a Power Star in the Mushroom Kingdom.
 */
public class PowerStarTrophyItem extends Item {
    public PowerStarTrophyItem() {
        super(new Properties().stacksTo(64).rarity(Rarity.EPIC));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            level.playSound(null, player.blockPosition(), ModSounds.STAR_SPAWN.get(), SoundSource.PLAYERS, 0.7f, 1.15f);
            if (Sm64Dimension.isMushroomKingdom(serverLevel)) {
                Sm64ParticlePacket.send(serverLevel, Sm64ParticlePacket.SPARKLE,
                        player.getX(), player.getY() + 1.4, player.getZ(), 10, 0.55f, 1.0f, 0xFFE866);
            } else {
                serverLevel.sendParticles(
                        ParticleTypes.END_ROD,
                        player.getX(), player.getY() + 1.4, player.getZ(),
                        16, 0.45, 0.45, 0.45, 0.08
                );
            }
            player.getCooldowns().addCooldown(this, 30);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("★ A radiant Power Star from Peach's Castle").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("Right-click for a celebratory sparkle chime.").withStyle(ChatFormatting.GRAY));
    }
}
