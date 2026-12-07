package com.synota.core.mixin;

import com.synota.core.compat.StructureJigsawSanitizer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs at {@code <init>} {@code HEAD} (ahead of Structure Essentials' {@code BlockInfoMixin#onInit}
 * at {@code RETURN}) to replace missing optional-compat Jigsaw {@code final_state} blocks with
 * {@code minecraft:air} so Trial Chambers and other structures load cleanly.
 */
@Mixin(value = StructureTemplate.StructureBlockInfo.class, priority = 500)
public abstract class StructureBlockInfoJigsawSanitizerMixin {

    @Inject(
            method = "<init>(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("HEAD"),
            require = 0
    )
    private static void synota$sanitizeMissingJigsawFinalState(
            BlockPos pos,
            BlockState state,
            CompoundTag nbt,
            CallbackInfo ci
    ) {
        StructureJigsawSanitizer.sanitizeIfInvalid(state, nbt);
    }
}
