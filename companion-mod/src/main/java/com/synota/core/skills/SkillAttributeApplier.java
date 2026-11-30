package com.synota.core.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Computes and applies all passive attribute modifiers from a player's unlocked roguelike perks
 * (plus any active timed overdrive buffs) using deterministic per-(attribute, operation) UUIDs.
 * Zero stale modifiers ever accumulate across respawns, dimension transfers, or respecs.
 */
public final class SkillAttributeApplier {
    private static final Set<String> MANAGED_ATTRIBUTES = new HashSet<>();

    static {
        for (SkillPerk perk : SkillRegistry.allPerks()) {
            for (SkillPerk.AttributeBonus bonus : perk.attributeBonuses) {
                MANAGED_ATTRIBUTES.add(bonus.attributeId());
            }
        }
        // Temporary active-buff attributes
        MANAGED_ATTRIBUTES.add("puffish_attributes:melee_damage");
        MANAGED_ATTRIBUTES.add("minecraft:generic.attack_speed");
        MANAGED_ATTRIBUTES.add("puffish_attributes:life_steal");
        MANAGED_ATTRIBUTES.add("puffish_attributes:ranged_damage");
        MANAGED_ATTRIBUTES.add("irons_spellbooks:spell_power");
        MANAGED_ATTRIBUTES.add("puffish_attributes:magic_damage");
    }

    private SkillAttributeApplier() {}

    public static void applyAll(ServerPlayer player, PlayerSkillData data) {
        if (player == null || data == null) return;

        Map<String, Double> additions = new HashMap<>();
        Map<String, Double> multBases = new HashMap<>();

        // 1. Aggregate permanent unlocked perk bonuses
        for (Map.Entry<String, Integer> entry : data.getPerkRanksView().entrySet()) {
            SkillPerk perk = SkillRegistry.get(entry.getKey());
            int rank = entry.getValue();
            if (perk == null || rank <= 0) continue;
            for (SkillPerk.AttributeBonus b : perk.attributeBonuses) {
                if (b.operation() == AttributeModifier.Operation.ADDITION) {
                    additions.merge(b.attributeId(), b.amountPerRank() * rank, Double::sum);
                } else if (b.operation() == AttributeModifier.Operation.MULTIPLY_BASE) {
                    multBases.merge(b.attributeId(), b.amountPerRank() * rank, Double::sum);
                }
            }
        }

        // 2. Layer active timed buffs from SkillActiveExecutor
        long now = player.level().getGameTime();
        if (SkillActiveExecutor.isBloodlustActive(player, now)) {
            multBases.merge("puffish_attributes:melee_damage", 0.25, Double::sum);
            multBases.merge("minecraft:generic.attack_speed", 0.35, Double::sum);
            additions.merge("puffish_attributes:life_steal", 0.10, Double::sum);
        }
        if (SkillActiveExecutor.isHawkeyeActive(player, now)) {
            multBases.merge("puffish_attributes:ranged_damage", 0.30, Double::sum);
        }
        if (SkillActiveExecutor.isOverchargeActive(player, now)) {
            multBases.merge("irons_spellbooks:spell_power", 0.30, Double::sum);
            multBases.merge("puffish_attributes:magic_damage", 0.30, Double::sum);
        }

        // 3. Apply or remove cleanly for every managed attribute
        float prevMaxHealth = player.getMaxHealth();
        float prevHealth = player.getHealth();

        for (String attrId : MANAGED_ATTRIBUTES) {
            ResourceLocation rl = ResourceLocation.tryParse(attrId);
            if (rl == null) continue;
            Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(rl);
            if (attr == null) continue;
            AttributeInstance inst = player.getAttribute(attr);
            if (inst == null) continue;

            applySingle(inst, attrId, AttributeModifier.Operation.ADDITION, additions.getOrDefault(attrId, 0.0));
            applySingle(inst, attrId, AttributeModifier.Operation.MULTIPLY_BASE, multBases.getOrDefault(attrId, 0.0));
        }

        float newMaxHealth = player.getMaxHealth();
        if (newMaxHealth > prevMaxHealth && prevHealth > 0.0f) {
            // Heal the newly gained bonus max HP when drafting vitality/titan heart!
            float gain = newMaxHealth - prevMaxHealth;
            player.setHealth(Math.min(newMaxHealth, prevHealth + gain));
        } else if (prevHealth > newMaxHealth) {
            player.setHealth(newMaxHealth);
        }
    }

    private static void applySingle(
            AttributeInstance inst,
            String attrId,
            AttributeModifier.Operation op,
            double totalValue
    ) {
        UUID uuid = deterministicUuid(attrId, op);
        AttributeModifier existing = inst.getModifier(uuid);
        if (Math.abs(totalValue) < 1e-6) {
            if (existing != null) {
                inst.removeModifier(uuid);
            }
            return;
        }
        if (existing != null && Math.abs(existing.getAmount() - totalValue) < 1e-6 && existing.getOperation() == op) {
            return;
        }
        if (existing != null) {
            inst.removeModifier(uuid);
        }
        inst.addPermanentModifier(new AttributeModifier(uuid, "synota_skill:" + attrId, totalValue, op));
    }

    private static UUID deterministicUuid(String attrId, AttributeModifier.Operation op) {
        String key = "synota_roguelike_skill:" + attrId + ":" + op.name();
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }
}
