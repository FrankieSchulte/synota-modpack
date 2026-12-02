package com.synota.core.skills;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Immutable definition of a single roguelike combat perk across Melee, Ranged, Magic, or Defense.
 */
public final class SkillPerk {
    public record AttributeBonus(String attributeId, AttributeModifier.Operation operation, double amountPerRank) {}

    public final String id;
    public final String name;
    public final SkillCategory category;
    public final PerkSubcategory subcategory;
    public final SkillRarity rarity;
    public final int maxRank;
    public final String iconItemId;
    public final List<AttributeBonus> attributeBonuses;
    private final IntFunction<String> descriptionSupplier;

    private SkillPerk(Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.category = b.category;
        this.subcategory = b.subcategory;
        this.rarity = b.rarity;
        this.maxRank = b.maxRank;
        this.iconItemId = b.iconItemId;
        this.attributeBonuses = Collections.unmodifiableList(new ArrayList<>(b.attributeBonuses));
        this.descriptionSupplier = b.descriptionSupplier;
    }

    public String describeForRank(int rank) {
        int clamped = Math.max(1, Math.min(maxRank, rank));
        return descriptionSupplier.apply(clamped);
    }

    public static Builder builder(String id, String name, SkillCategory category, PerkSubcategory subcategory, SkillRarity rarity) {
        return new Builder(id, name, category, subcategory, rarity);
    }

    public static final class Builder {
        private final String id;
        private final String name;
        private final SkillCategory category;
        private final PerkSubcategory subcategory;
        private final SkillRarity rarity;
        private int maxRank = 5;
        private String iconItemId;
        private final List<AttributeBonus> attributeBonuses = new ArrayList<>();
        private IntFunction<String> descriptionSupplier = r -> "";

        private Builder(String id, String name, SkillCategory category, PerkSubcategory subcategory, SkillRarity rarity) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.subcategory = subcategory;
            this.rarity = rarity;
            this.iconItemId = category.iconItemId;
            if (rarity == SkillRarity.LEGENDARY) {
                this.maxRank = 3;
            } else if (rarity == SkillRarity.EPIC) {
                this.maxRank = 4;
            }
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
            this.attributeBonuses.add(new AttributeBonus(attributeId, AttributeModifier.Operation.ADD_VALUE, perRank));
            return this;
        }

        public Builder attrMultBase(String attributeId, double perRank) {
            this.attributeBonuses.add(new AttributeBonus(attributeId, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, perRank));
            return this;
        }

        public Builder desc(IntFunction<String> supplier) {
            this.descriptionSupplier = supplier;
            return this;
        }

        public SkillPerk build() {
            return new SkillPerk(this);
        }
    }
}
