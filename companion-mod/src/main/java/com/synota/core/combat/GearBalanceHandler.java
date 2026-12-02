package com.synota.core.combat;

import com.google.common.collect.Multimap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collection;
import java.util.UUID;

/**
 * Applies Synota's DPS-driven item attribute rebalances (melee damage/speed, armor defense/toughness/KB res),
 * ranged firearm damage scale multipliers, and curated boss HP rebalances cleanly at runtime so
 * both live combat and client tooltips stay 100% in sync without patching third-party JARs.
 */
public final class GearBalanceHandler {
    private static final UUID MELEE_DMG_UUID = UUID.fromString("e31a9b01-7c2d-4e5a-9b01-51a07a000001");
    private static final UUID MELEE_SPD_UUID = UUID.fromString("e31a9b01-7c2d-4e5a-9b01-51a07a000002");
    private static final UUID ARMOR_DEF_UUID = UUID.fromString("e31a9b01-7c2d-4e5a-9b01-51a07a000003");
    private static final UUID ARMOR_TGH_UUID = UUID.fromString("e31a9b01-7c2d-4e5a-9b01-51a07a000004");
    private static final UUID ARMOR_KBR_UUID = UUID.fromString("e31a9b01-7c2d-4e5a-9b01-51a07a000005");
    private static final UUID BOSS_HP_UUID   = UUID.fromString("e31a9b01-7c2d-4e5a-9b01-51a07a000006");

    private static final String NBT_BOSS_HP_TUNED = "synota_boss_hp_tuned_v2";

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        Item item = stack.getItem();
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(item);
        if (rl == null) return;
        String id = rl.toString();

        // 1. Melee Weapon Stat Rebalance (MAINHAND)
        if (event.getSlotType() == EquipmentSlot.MAINHAND) {
            CombatBalanceTable.MeleeOverride mo = CombatBalanceTable.MELEE_OVERRIDES.get(id);
            if (mo != null) {
                Multimap<Attribute, AttributeModifier> existing = event.getModifiers();
                if (!Double.isNaN(mo.targetTotalDamage())) {
                    double curTotal = 1.0 + sumAdditions(existing.get(Attributes.ATTACK_DAMAGE));
                    double delta = mo.targetTotalDamage() - curTotal;
                    if (Math.abs(delta) > 0.01) {
                        event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                                MELEE_DMG_UUID, "synota_weapon_balance_dmg", delta, AttributeModifier.Operation.ADDITION));
                    }
                }
                if (!Double.isNaN(mo.targetAttackSpeed())) {
                    double curSpeed = 4.0 + sumAdditions(existing.get(Attributes.ATTACK_SPEED));
                    double delta = mo.targetAttackSpeed() - curSpeed;
                    if (Math.abs(delta) > 0.005) {
                        event.addModifier(Attributes.ATTACK_SPEED, new AttributeModifier(
                                MELEE_SPD_UUID, "synota_weapon_balance_spd", delta, AttributeModifier.Operation.ADDITION));
                    }
                }
            }
        }

        // 2. Armor Piece Stat Rebalance (Matching EquipmentSlot)
        if (item instanceof ArmorItem armorItem && event.getSlotType() == armorItem.getEquipmentSlot()) {
            CombatBalanceTable.ArmorPieceTarget at = CombatBalanceTable.ARMOR_OVERRIDES.get(id);
            if (at != null) {
                Multimap<Attribute, AttributeModifier> existing = event.getModifiers();
                double curArmor = sumAdditions(existing.get(Attributes.ARMOR));
                double armorDelta = at.armor() - curArmor;
                if (Math.abs(armorDelta) > 0.01) {
                    event.addModifier(Attributes.ARMOR, new AttributeModifier(
                            slotUuid(ARMOR_DEF_UUID, event.getSlotType()), "synota_armor_balance_def", armorDelta, AttributeModifier.Operation.ADDITION));
                }

                double curTough = sumAdditions(existing.get(Attributes.ARMOR_TOUGHNESS));
                double toughDelta = at.toughness() - curTough;
                if (Math.abs(toughDelta) > 0.01) {
                    event.addModifier(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(
                            slotUuid(ARMOR_TGH_UUID, event.getSlotType()), "synota_armor_balance_tgh", toughDelta, AttributeModifier.Operation.ADDITION));
                }

                double curKb = sumAdditions(existing.get(Attributes.KNOCKBACK_RESISTANCE));
                double kbDelta = at.knockbackRes() - curKb;
                if (Math.abs(kbDelta) > 0.005) {
                    event.addModifier(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(
                            slotUuid(ARMOR_KBR_UUID, event.getSlotType()), "synota_armor_balance_kbr", kbDelta, AttributeModifier.Operation.ADDITION));
                }
            }
        }
    }

    /**
     * Applies firearm / ranged weapon damage scale multipliers so rebalanced guns & bows
     * deal the exact DPS shown in their tooltips.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRangedDamageRebalance(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getAmount() <= 0.0f) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        // Only scale indirect/projectile hits (never melee swings with a gun)
        if (event.getSource().getDirectEntity() == player) return;

        ItemStack held = player.getMainHandItem();
        CombatBalanceTable.RangedProfile profile = resolveHeldRangedProfile(held);
        if (profile == null) {
            profile = resolveHeldRangedProfile(player.getOffhandItem());
        }
        if (profile != null && Math.abs(profile.damageScaleMult() - 1.0) > 0.005) {
            event.setAmount((float) (event.getAmount() * profile.damageScaleMult()));
        }
    }

    /**
     * Applies curated Tier-aligned Max HP adjustments to bosses whose mod lacks HP config knobs
     * (e.g., Aether Slider/Valkyrie Queen/Sun Spirit, Born in Chaos Lord Pumpkinhead).
     */
    @SubscribeEvent
    public void onBossJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Mob mob)) return;

        ResourceLocation typeId = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        if (typeId == null) return;
        Double targetHp = CombatBalanceTable.BOSS_TARGET_MAX_HP.get(typeId.toString());
        if (targetHp == null || targetHp <= 0.0) return;

        CompoundTag pd = mob.getPersistentData();
        if (pd.getBoolean(NBT_BOSS_HP_TUNED)) return;
        pd.putBoolean(NBT_BOSS_HP_TUNED, true);

        AttributeInstance maxHp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp == null) return;

        float prevMax = mob.getMaxHealth();
        boolean wasFull = mob.getHealth() >= prevMax - 1.0f;
        float healthRatio = prevMax > 0.0f ? Math.min(1.0f, mob.getHealth() / prevMax) : 1.0f;

        if (maxHp.getModifier(BOSS_HP_UUID) != null) {
            maxHp.removeModifier(BOSS_HP_UUID);
        }

        double base = maxHp.getBaseValue();
        double delta = targetHp - base;
        if (Math.abs(delta) > 1.0) {
            maxHp.addPermanentModifier(new AttributeModifier(
                    BOSS_HP_UUID, "synota_boss_hp_balance", delta, AttributeModifier.Operation.ADDITION));
        }

        float newMax = mob.getMaxHealth();
        if (wasFull || mob.getHealth() > newMax) {
            mob.setHealth(newMax);
        } else if (Math.abs(newMax - prevMax) > 1.0f && mob.isAlive()) {
            mob.setHealth(Math.max(1.0f, Math.min(newMax, healthRatio * newMax)));
        }
    }

    private static CombatBalanceTable.RangedProfile resolveHeldRangedProfile(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return rl == null ? null : CombatBalanceTable.RANGED_PROFILES.get(rl.toString());
    }

    private static double sumAdditions(Collection<AttributeModifier> modifiers) {
        if (modifiers == null || modifiers.isEmpty()) return 0.0;
        double sum = 0.0;
        for (AttributeModifier mod : modifiers) {
            if (mod.getOperation() == AttributeModifier.Operation.ADDITION) {
                sum += mod.getAmount();
            }
        }
        return sum;
    }

    private static UUID slotUuid(UUID base, EquipmentSlot slot) {
        return new UUID(base.getMostSignificantBits(), base.getLeastSignificantBits() + slot.ordinal() * 17L);
    }
}
