package com.synota.mario64.item;

import com.synota.mario64.Mario64Mod;
import com.synota.mario64.config.Mario64Config;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Keepsake Red Plumber's Cap dropped by King Bob-omb atop Bob-omb Summit.
 */
public class PlumbersCapItem extends ArmorItem {
    public static final ArmorMaterial CAP_MATERIAL = new ArmorMaterial() {
        @Override
        public int getDurabilityForType(ArmorItem.Type type) {
            return 420;
        }

        @Override
        public int getDefenseForType(ArmorItem.Type type) {
            return 2;
        }

        @Override
        public int getEnchantmentValue() {
            return 18;
        }

        @Override
        public SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_LEATHER;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.EMPTY;
        }

        @Override
        public String getName() {
            return Mario64Mod.MOD_ID + ":plumbers_cap";
        }

        @Override
        public float getToughness() {
            return 0.5f;
        }

        @Override
        public float getKnockbackResistance() {
            return 0.0f;
        }
    };

    public PlumbersCapItem() {
        super(CAP_MATERIAL, Type.HELMET, new Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public @Nullable String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return Mario64Mod.MOD_ID + ":textures/models/armor/plumbers_cap_layer_1.png";
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Dropped by King Bob-omb atop Bob-omb Summit!").withStyle(ChatFormatting.RED));
        if (Mario64Config.COMMON.enableMovementWithCapInOverworld.get()) {
            tooltip.add(Component.literal("Grants SM64 acrobatic physics in the Overworld!").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.literal("A proud keepsake of the Mushroom Kingdom.").withStyle(ChatFormatting.GRAY));
        }
    }
}
