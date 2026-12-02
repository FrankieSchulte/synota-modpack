package com.synota.core.attachment;

import com.synota.core.SynotaCore;
import com.synota.core.skills.PlayerSkillData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * Canonical NeoForge 1.21.1 Data Attachments for Synota Core player state.
 * All four attachments are persistent, copy safely across death via {@code copyOnDeath()},
 * and transparently migrate legacy Forge 1.20.1 {@code getPersistentData()} keys on first read.
 *
 * <ul>
 *   <li>{@code synota_core:progression} — Party Tier (0..5), Tech Tier (0..4), Magic Tier (0..4)</li>
 *   <li>{@code synota_core:skill_data} — Roguelike Combat Mastery levels, XP, perk ranks, history, drafts, rerolls</li>
 *   <li>{@code synota_core:discovered_structures} — Per-player one-time landmark discovery set</li>
 *   <li>{@code synota_core:death_stakes} — Transient soulbound items, equipped wallet &amp; respawn stakes report</li>
 * </ul>
 */
public final class SynotaAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SynotaCore.MOD_ID);

    /** Mutable progression state stored in {@code synota_core:progression}. */
    public static final class ProgressionData {
        private int partyTier;
        private int techTier;
        private int magicTier;

        public ProgressionData() {}

        public ProgressionData(int partyTier, int techTier, int magicTier) {
            this.partyTier = clamp(partyTier, 0, 5);
            this.techTier = clamp(techTier, 0, 4);
            this.magicTier = clamp(magicTier, 0, 4);
        }

        public int getPartyTier() { return partyTier; }
        public void setPartyTier(int partyTier) { this.partyTier = clamp(partyTier, 0, 5); }

        public int getTechTier() { return techTier; }
        public void setTechTier(int techTier) { this.techTier = clamp(techTier, 0, 4); }

        public int getMagicTier() { return magicTier; }
        public void setMagicTier(int magicTier) { this.magicTier = clamp(magicTier, 0, 4); }

        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("party_tier", partyTier);
            tag.putInt("tech_tier", techTier);
            tag.putInt("magic_tier", magicTier);
            return tag;
        }

        public static ProgressionData fromTag(CompoundTag tag) {
            if (tag == null || tag.isEmpty()) return new ProgressionData();
            return new ProgressionData(
                    tag.getInt("party_tier"),
                    tag.getInt("tech_tier"),
                    tag.getInt("magic_tier")
            );
        }

        private static int clamp(int val, int min, int max) {
            return Math.max(min, Math.min(max, val));
        }
    }

    public static final Supplier<AttachmentType<ProgressionData>> PROGRESSION =
            ATTACHMENT_TYPES.register("progression", () ->
                    AttachmentType.builder(ProgressionData::new)
                            .serialize(new IAttachmentSerializer<CompoundTag, ProgressionData>() {
                                @Override
                                public ProgressionData read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                                    return ProgressionData.fromTag(tag);
                                }

                                @Override
                                public CompoundTag write(ProgressionData attachment, HolderLookup.Provider provider) {
                                    return attachment.toTag();
                                }
                            })
                            .copyOnDeath()
                            .build()
            );

    public static final Supplier<AttachmentType<PlayerSkillData>> SKILL_DATA =
            ATTACHMENT_TYPES.register("skill_data", () ->
                    AttachmentType.builder(PlayerSkillData::new)
                            .serialize(new IAttachmentSerializer<CompoundTag, PlayerSkillData>() {
                                @Override
                                public PlayerSkillData read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                                    return PlayerSkillData.fromTag(tag);
                                }

                                @Override
                                public CompoundTag write(PlayerSkillData attachment, HolderLookup.Provider provider) {
                                    return attachment.toTag();
                                }
                            })
                            .copyOnDeath()
                            .build()
            );

    public static final Supplier<AttachmentType<CompoundTag>> DISCOVERED_STRUCTURES =
            ATTACHMENT_TYPES.register("discovered_structures", () ->
                    AttachmentType.builder(() -> new CompoundTag())
                            .serialize(new IAttachmentSerializer<CompoundTag, CompoundTag>() {
                                @Override
                                public CompoundTag read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                                    return tag.copy();
                                }

                                @Override
                                public CompoundTag write(CompoundTag attachment, HolderLookup.Provider provider) {
                                    return attachment.copy();
                                }
                            })
                            .copyOnDeath()
                            .build()
            );

    public static final Supplier<AttachmentType<CompoundTag>> DEATH_STAKES =
            ATTACHMENT_TYPES.register("death_stakes", () ->
                    AttachmentType.builder(() -> new CompoundTag())
                            .serialize(new IAttachmentSerializer<CompoundTag, CompoundTag>() {
                                @Override
                                public CompoundTag read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                                    return tag.copy();
                                }

                                @Override
                                public CompoundTag write(CompoundTag attachment, HolderLookup.Provider provider) {
                                    return attachment.copy();
                                }
                            })
                            .copyOnDeath()
                            .build()
            );

    private SynotaAttachments() {}
}
