package com.synota.core.skills;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Immutable definition of a single roguelike perk, legendary proc, capstone, or activatable ability.
 */
public final class SkillPerk {
    public record AttributeBonus(String attributeId, AttributeModifier.Operation operation, double amountPerRank) {}

    public final String id;
    public final String name;
    public final SkillCategory category;
    public final SkillRarity rarity;
    public final boolean activeAbility;
    public final int baseCooldownSeconds;
    public final int maxRank;
    public final String iconItemId;
    public final List<AttributeBonus> attributeBonuses;
    private final IntFunction<String> descriptionSupplier;

    private SkillPerk(Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.category = b.category;
        this.rarity = b.rarity;
        this.activeAbility = b.activeAbility;
        this.baseCooldownSeconds = b.baseCooldownSeconds;
        this.maxRank = b.maxRank;
        this.iconItemId = b.iconItemId;
        this.attributeBonuses = Collections.unmodifiableList(new ArrayList<>(b.attributeBonuses));
        this.descriptionSupplier = b.descriptionSupplier;
    }

    public String describeForRank(int rank) {
        int clamped = Math.max(1, Math.min(maxRank, rank));
        return descriptionSupplier.apply(clamped);
    }

    public int cooldownSecondsForRank(int rank) {
        if (!activeAbility || baseCooldownSeconds <= 0) return 0;
        int extra = Math.max(0, rank - 1);
        return Math.max(6, Math.round(baseCooldownSeconds * (1.0f - extra * 0.12f)));
    }

    public static Builder builder(String id, String name, SkillCategory category, SkillRarity rarity) {
        return new Builder(id, name, category, rarity);
    }

    public static final class Builder {
        private final String id;
        private final String name;
        private final SkillCategory category;
        private final SkillRarity rarity;
        private boolean activeAbility = false;
        private int baseCooldownSeconds = 0;
        private int maxRank = 5;
        private String iconItemId = "minecraft:nether_star";
        private final List<AttributeBonus> attributeBonuses = new ArrayList<>();
        private IntFunction<String> descriptionSupplier = r -> "";

        private Builder(String id, String name, SkillCategory category, SkillRarity rarity) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.rarity = rarity;
            this.iconItemId = category.iconItemId;
            if (rarity == SkillRarity.LEGENDARY) {
                this.maxRank = 3;
            } else if (rarity == SkillRarity.MYTHIC) {
                this.maxRank = 3;
            } else if (rarity == SkillRarity.EPIC) {
                this.maxRank = 4;
            }
        }

        public Builder active(int cooldownSeconds) {
            this.activeAbility = true;
            this.baseCooldownSeconds = cooldownSeconds;
            return this;
        }

        public Builder maxRank(int maxRank) {
            this.maxRank = maxRank;
            return this;
        }

        public Builder icon(String iconItemId) {
            this.iconItemId = iconItemId;
            return this;
        }

        public Builder attrAdd(String attributeId, double perRank) {
            this.attributeBonuses.add(new AttributeBonus(attributeId, AttributeModifier.Operation.ADDITION, perRank));
            return this;
        }

        public Builder attrMultBase(String attributeId, double perRank) {
            this.attributeBonuses.add(new AttributeBonus(attributeId, AttributeModifier.Operation.MULTIPLY_BASE, perRank));
            return this;
        }

        public Builder desc(IntFunction<String> supplier) {
            this.descriptionSupplier = supplier;
            return this;
        }

        public Builder desc(String staticText) {
            this.descriptionSupplier = r -> staticText;
            return this;
        }

        public SkillPerk build() {
            return new SkillPerk(this);
        }
    }
}
