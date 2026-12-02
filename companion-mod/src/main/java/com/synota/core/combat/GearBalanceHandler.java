package com.synota.core.combat;

import com.synota.core.SynotaCore;
import com.synota.core.skills.WeaponClassifier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.List;
import java.util.Locale;

/**
 * Applies Synota's DPS-driven item attribute rebalances (melee damage/speed, armor defense/toughness/KB res),
 * ranged firearm damage scale multipliers, and curated boss HP rebalances cleanly at runtime so
 * both live combat and client tooltips stay 100% in sync without patching third-party JARs.
 */
public final class GearBalanceHandler {
    private static final ResourceLocation MELEE_DMG_ID = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "weapon_balance_dmg");
    private static final ResourceLocation MELEE_SPD_ID = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "weapon_balance_spd");
    private static final ResourceLocation BOSS_HP_ID   = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "boss_hp_balance");

    private static final String NBT_BOSS_HP_TUNED = "synota_boss_hp_tuned_v2";

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        Item item = stack.getItem();
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(item);
        String id = rl.toString();

        // Preserve Tier 5 Convergence Apex gear (Modern Industrialization Quantum) untouched
        if (id.startsWith("modern_industrialization:quantum_")) {
            return;
        }

        List<ItemAttributeModifiers.Entry> existing = event.getModifiers();

        // 1. Melee Weapon Stat Rebalance (MAINHAND)
        CombatBalanceTable.MeleeOverride mo = CombatBalanceTable.MELEE_OVERRIDES.get(id);
        if (mo != null) {
            if (!Double.isNaN(mo.targetTotalDamage())) {
                double curTotal = 1.0 + sumAdditions(existing, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND);
                double delta = mo.targetTotalDamage() - curTotal;
                if (Math.abs(delta) > 0.01) {
                    event.addModifier(
                            Attributes.ATTACK_DAMAGE,
                            new AttributeModifier(MELEE_DMG_ID, delta, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND
                    );
                }
            }
            if (!Double.isNaN(mo.targetAttackSpeed())) {
                double curSpeed = 4.0 + sumAdditions(existing, Attributes.ATTACK_SPEED, EquipmentSlot.MAINHAND);
                double delta = mo.targetAttackSpeed() - curSpeed;
                if (Math.abs(delta) > 0.005) {
                    event.addModifier(
                            Attributes.ATTACK_SPEED,
                            new AttributeModifier(MELEE_SPD_ID, delta, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND
                    );
                }
            }
        }

        // 2. Armor Piece Stat Rebalance (Matching EquipmentSlot)
        if (item instanceof ArmorItem armorItem) {
            CombatBalanceTable.ArmorPieceTarget at = CombatBalanceTable.ARMOR_OVERRIDES.get(id);
            if (at != null) {
                EquipmentSlot slot = armorItem.getEquipmentSlot();
                EquipmentSlotGroup slotGroup = EquipmentSlotGroup.bySlot(slot);

                double curArmor = sumAdditions(existing, Attributes.ARMOR, slot);
                double armorDelta = at.armor() - curArmor;
                if (Math.abs(armorDelta) > 0.01) {
                    event.addModifier(
                            Attributes.ARMOR,
                            new AttributeModifier(slotModId("armor_balance_def", slot), armorDelta, AttributeModifier.Operation.ADD_VALUE),
                            slotGroup
                    );
                }

                double curTough = sumAdditions(existing, Attributes.ARMOR_TOUGHNESS, slot);
                double toughDelta = at.toughness() - curTough;
                if (Math.abs(toughDelta) > 0.01) {
                    event.addModifier(
                            Attributes.ARMOR_TOUGHNESS,
                            new AttributeModifier(slotModId("armor_balance_tgh", slot), toughDelta, AttributeModifier.Operation.ADD_VALUE),
                            slotGroup
                    );
                }

                double curKb = sumAdditions(existing, Attributes.KNOCKBACK_RESISTANCE, slot);
                double kbDelta = at.knockbackRes() - curKb;
                if (Math.abs(kbDelta) > 0.005) {
                    event.addModifier(
                            Attributes.KNOCKBACK_RESISTANCE,
                            new AttributeModifier(slotModId("armor_balance_kbr", slot), kbDelta, AttributeModifier.Operation.ADD_VALUE),
                            slotGroup
                    );
                }
            }
        }
    }

    /**
     * Applies firearm / ranged weapon damage scale multipliers so rebalanced guns (including
     * Scorched Guns Neoforged projectiles and beam weapons) &amp; bows deal the exact DPS shown in their tooltips.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRangedDamageRebalance(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getNewDamage() <= 0.0f) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;

        // Only scale indirect/projectile hits or Scorched Guns beam/bullet damage (never bayonet/melee swings with a gun)
        if (event.getSource().getDirectEntity() == player) {
            String msgId = event.getSource().getMsgId() == null ? "" : event.getSource().getMsgId().toLowerCase(Locale.ROOT);
            boolean isGunBeam = msgId.contains("bullet") || msgId.contains("beam")
                    || msgId.contains("laser") || msgId.contains("scguns");
            if (!isGunBeam) {
                return;
            }
        }

        ItemStack held = player.getMainHandItem();
        CombatBalanceTable.RangedProfile profile = resolveHeldRangedProfile(held);
        if (profile == null) {
            profile = resolveHeldRangedProfile(player.getOffhandItem());
        }
        if (profile != null && Math.abs(profile.damageScaleMult() - 1.0) > 0.005) {
            event.setNewDamage((float) (event.getNewDamage() * profile.damageScaleMult()));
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

        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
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

        if (maxHp.hasModifier(BOSS_HP_ID)) {
            maxHp.removeModifier(BOSS_HP_ID);
        }

        double base = maxHp.getBaseValue();
        double delta = targetHp - base;
        if (Math.abs(delta) > 1.0) {
            maxHp.addPermanentModifier(new AttributeModifier(
                    BOSS_HP_ID, delta, AttributeModifier.Operation.ADD_VALUE));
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
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        CombatBalanceTable.RangedProfile explicit = CombatBalanceTable.RANGED_PROFILES.get(rl.toString());
        if (explicit != null) return explicit;
        if (WeaponClassifier.isScorchedGun(stack.getItem())) {
            return WeaponDpsCalculator.resolveScorchedGunProfile(stack);
        }
        return null;
    }

    private static double sumAdditions(
            List<ItemAttributeModifiers.Entry> entries,
            Holder<Attribute> attribute,
            EquipmentSlot slot
    ) {
        if (entries == null || entries.isEmpty()) return 0.0;
        double sum = 0.0;
        for (ItemAttributeModifiers.Entry entry : entries) {
            if (entry.attribute().equals(attribute)
                    && entry.slot().test(slot)
                    && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                sum += entry.modifier().amount();
            }
        }
        return sum;
    }

    private static ResourceLocation slotModId(String prefix, EquipmentSlot slot) {
        return ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, prefix + "_" + slot.getName());
    }
}
