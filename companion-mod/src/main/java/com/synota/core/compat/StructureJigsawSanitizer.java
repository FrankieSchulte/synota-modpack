package com.synota.core.compat;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.synota.core.SynotaCore;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sanitizes Jigsaw block {@code final_state} strings referencing uninstalled optional-compat mod blocks
 * (e.g. Not Enough Trials pieces referencing {@code twilightforest:bamboo_banister}, {@code quark:*}, or
 * {@code create:*}) before Structure Essentials' {@code BlockInfoMixin#onInit} throws a hard
 * {@link RuntimeException} and aborts loading the entire Trial Chamber piece.
 *
 * <p>Falls back to {@code "minecraft:air"}, matching vanilla {@code JigsawBlockEntity}'s own fallback.
 */
public final class StructureJigsawSanitizer {
    public static final String FALLBACK_STATE = "minecraft:air";
    private static final Set<String> LOGGED_INVALID_STATES = ConcurrentHashMap.newKeySet();

    private StructureJigsawSanitizer() {}

    /**
     * Extracts the raw block ID prefix (before {@code '['} properties or {@code '{'} NBT) from a
     * serialized Jigsaw {@code final_state} string. Returns {@code null} if blank or malformed.
     */
    @Nullable
    public static String extractBlockId(@Nullable String finalState) {
        if (finalState == null) {
            return null;
        }
        String trimmed = finalState.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        int end = trimmed.length();
        int bracket = trimmed.indexOf('[');
        if (bracket >= 0 && bracket < end) {
            end = bracket;
        }
        int brace = trimmed.indexOf('{');
        if (brace >= 0 && brace < end) {
            end = brace;
        }
        String id = trimmed.substring(0, end).trim();
        return id.isEmpty() ? null : id;
    }

    /**
     * Returns {@code true} if {@code finalState} has bracketed blockstate properties or inline NBT.
     */
    public static boolean hasPropertiesOrNbt(@Nullable String finalState) {
        if (finalState == null) {
            return false;
        }
        return finalState.indexOf('[') >= 0 || finalState.indexOf('{') >= 0;
    }

    /**
     * Checks whether a Jigsaw {@code final_state} string resolves to a registered block (and valid
     * properties/NBT if present). Pure-Java prefix check first so valid vanilla states stay fast.
     */
    public static boolean isValidFinalState(@Nullable String finalState) {
        String rawId = extractBlockId(finalState);
        if (rawId == null) {
            return false;
        }
        ResourceLocation blockId = ResourceLocation.tryParse(rawId);
        if (blockId == null || !BuiltInRegistries.BLOCK.containsKey(blockId)) {
            return false;
        }
        if (!hasPropertiesOrNbt(finalState)) {
            return true;
        }
        try {
            BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), finalState, true);
            return true;
        } catch (CommandSyntaxException e) {
            return false;
        }
    }

    /**
     * Mutates {@code nbt}'s {@code final_state} to {@value #FALLBACK_STATE} in place when {@code state}
     * is a Jigsaw block whose {@code final_state} references an unknown block or invalid property.
     */
    public static void sanitizeIfInvalid(@Nullable BlockState state, @Nullable CompoundTag nbt) {
        if (state == null || nbt == null || !state.is(Blocks.JIGSAW)) {
            return;
        }
        if (!nbt.contains("final_state", Tag.TAG_STRING)) {
            return;
        }
        String finalState = nbt.getString("final_state");
        if (isValidFinalState(finalState)) {
            return;
        }
        nbt.putString("final_state", FALLBACK_STATE);
        if (LOGGED_INVALID_STATES.add(finalState)) {
            SynotaCore.LOGGER.info(
                    "[Synota] Sanitized missing Jigsaw final_state '{}' -> '{}' to prevent structure load failure.",
                    finalState,
                    FALLBACK_STATE
            );
        }
    }
}
