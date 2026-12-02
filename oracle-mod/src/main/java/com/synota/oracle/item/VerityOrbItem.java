package com.synota.oracle.item;

import com.synota.oracle.entity.VerityCompanionManager;
import com.synota.oracle.entity.VerityEntity;
import com.synota.oracle.registry.VerityRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Pocketable {@code synota_oracle:verity_orb} item created when Shift+Right-Clicking Verity
 * (or running {@code /verity pocket}). Right-Click to release Verity back into the world.
 *
 * <p>While carried inside the inventory (not held), Verity's voice audio plays through a muffled
 * low-pass filter and Verity knows it is tucked inside your bag.
 */
public final class VerityOrbItem extends Item {
    public static final String TAG_EXPRESSION = "VerityExpression";
    public static final String TAG_STAYING = "VerityStaying";
    public static final String TAG_OWNER = "VerityOwner";

    public VerityOrbItem(Properties properties) {
        super(properties);
    }

    public static ItemStack createFromEntity(VerityEntity entity, ServerPlayer owner) {
        ItemStack stack = new ItemStack(VerityRegistry.VERITY_ORB.get());
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_EXPRESSION, entity.getExpression());
        tag.putBoolean(TAG_STAYING, entity.isStaying());
        tag.putUUID(TAG_OWNER, owner.getUUID());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static ItemStack createDefault(ServerPlayer owner) {
        ItemStack stack = new ItemStack(VerityRegistry.VERITY_ORB.get());
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_EXPRESSION, "happy");
        tag.putBoolean(TAG_STAYING, false);
        tag.putUUID(TAG_OWNER, owner.getUUID());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.PASS;
        }

        BlockPos clicked = ctx.getClickedPos();
        Direction face = ctx.getClickedFace();
        Vec3 spawnPos = Vec3.atCenterOf(clicked.relative(face)).add(0.0, 0.25, 0.0);
        releaseOrb(sp, ctx.getItemInHand(), spawnPos);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }

        Vec3 look = sp.getLookAngle();
        Vec3 spawnPos = sp.getEyePosition().add(look.scale(1.8));
        releaseOrb(sp, stack, spawnPos);
        return InteractionResultHolder.consume(stack);
    }

    private static void releaseOrb(ServerPlayer player, ItemStack stack, Vec3 spawnPos) {
        String expression = "happy";
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (!customData.isEmpty()) {
            CompoundTag tag = customData.copyTag();
            if (tag.contains(TAG_EXPRESSION)) {
                expression = tag.getString(TAG_EXPRESSION);
            }
        }

        VerityEntity verity = VerityCompanionManager.summonAt(player, spawnPos, false);
        if (verity != null) {
            verity.setExpression(expression);
            player.level().playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 1.15f);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-click to release Verity into the world.").withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.literal("While tucked in your bag, Verity sounds muffled.").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Shift+Right-Click Verity to pocket again.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
