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
 * using deterministic per-(attribute, operation) UUIDs so rerolls, respecs, and respawns never
 * leave stale modifiers behind.
 */
public final class SkillAttributeApplier {
    private static final Set<String> MANAGED_ATTRIBUTES = new HashSet<>();

    static {
        for (SkillPerk perk : SkillRegistry.allPerks()) {
            for (SkillPerk.AttributeBonus bonus : perk.attributeBonuses) {
                MANAGED_ATTRIBUTES.add(bonus.attributeId());
            }
        }
        // Retired from direct magic offense perks in v0.9.35 to eliminate Puffish double-dipping on
        // Iron's Spells & Ars Nouveau; keep tracked here so existing players' stale modifiers are purged cleanly.
        MANAGED_ATTRIBUTES.add("puffish_attributes:magic_damage");
    }

    private SkillAttributeApplier() {}

    public static void applyAll(ServerPlayer player, PlayerSkillData data) {
        if (player == null || data == null) return;

        Map<String, Double> additions = new HashMap<>();
        Map<String, Double> multBases = new HashMap<>();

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
