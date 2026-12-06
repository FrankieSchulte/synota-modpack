package com.synota.core.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.potionstudios.biomeswevegone.world.level.levelgen.biome.selector.BWGBiomeSelectors", remap = false)
public abstract class LushStacksOceanMixin {
    @Shadow @Final private static ResourceKey<Biome>[][] OCEANS_BWG;
    @Shadow @Final private static ResourceKey<Biome>[][] OCEANS_2_BWG;

    @Inject(method = "<clinit>", at = @At("TAIL"), require = 1)
    private static void synota$restrictLushStacks(CallbackInfo ci) {
        // Keep Lush Stacks in the deep lukewarm ocean of BWG region 1 only.
        OCEANS_BWG[1][3] = Biomes.LUKEWARM_OCEAN;
        OCEANS_2_BWG[0][3] = Biomes.DEEP_LUKEWARM_OCEAN;
        OCEANS_2_BWG[1][3] = Biomes.LUKEWARM_OCEAN;
    }
}
