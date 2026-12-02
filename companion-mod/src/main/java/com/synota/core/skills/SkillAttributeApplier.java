package com.synota.core.skills;

import com.synota.core.SynotaCore;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Computes and applies all passive attribute modifiers from a player's unlocked roguelike perks
 * using deterministic per-(attribute, operation) {@link ResourceLocation} IDs so rerolls, respecs,
 * and respawns never leave stale modifiers behind.
 */
public final class SkillAttributeApplier {
    private static final Set<String> MANAGED_ATTRIBUTES = new HashSet<>();

    static {
        for (SkillPerk perk : SkillRegistry.allPerks()) {
            for (SkillPerk.AttributeBonus bonus : perk.attributeBonuses) {
                MANAGED_ATTRIBUTES.add(bonus.attributeId());
            }
        }
        // Retired from direct magic offense perks to eliminate Puffish double-dipping on
        // Iron's Spells & Ars Nouveau; keep tracked here so stale modifiers are purged cleanly.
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
                if (b.operation() == AttributeModifier.Operation.ADD_VALUE) {
                    additions.merge(b.attributeId(), b.amountPerRank() * rank, Double::sum);
                } else if (b.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                    multBases.merge(b.attributeId(), b.amountPerRank() * rank, Double::sum);
                }
            }
        }

        float prevMaxHealth = player.getMaxHealth();
        float prevHealth = player.getHealth();

        for (String attrId : MANAGED_ATTRIBUTES) {
            ResourceLocation rl = ResourceLocation.tryParse(attrId);
            if (rl == null) continue;
            Optional<Holder.Reference<Attribute>> attrOpt = BuiltInRegistries.ATTRIBUTE.getHolder(rl);
            if (attrOpt.isEmpty()) continue;
            AttributeInstance inst = player.getAttribute(attrOpt.get());
            if (inst == null) continue;

            applySingle(inst, attrId, AttributeModifier.Operation.ADD_VALUE, additions.getOrDefault(attrId, 0.0));
            applySingle(inst, attrId, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, multBases.getOrDefault(attrId, 0.0));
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
        ResourceLocation modId = deterministicId(attrId, op);
        AttributeModifier existing = inst.getModifier(modId);
        if (Math.abs(totalValue) < 1e-6) {
            if (existing != null) {
                inst.removeModifier(modId);
            }
            return;
        }
        if (existing != null && Math.abs(existing.amount() - totalValue) < 1e-6 && existing.operation() == op) {
            return;
        }
        if (existing != null) {
            inst.removeModifier(modId);
        }
        inst.addPermanentModifier(new AttributeModifier(modId, totalValue, op));
    }

    private static ResourceLocation deterministicId(String attrId, AttributeModifier.Operation op) {
        String sanitized = attrId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        String opTag = op == AttributeModifier.Operation.ADD_VALUE ? "add" : "mult_base";
        return ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "skill_" + sanitized + "_" + opTag);
    }
}
