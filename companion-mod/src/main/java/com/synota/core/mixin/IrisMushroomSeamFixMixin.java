package com.synota.core.mixin;

import com.synota.core.client.graphics.IrisMushroomSeamFix;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks Iris's {@code BlockMaterialMapping.createBlockStateIdMap} to remap waving 3D mushrooms out
 * of 2D cross-plane waving-plant material IDs so complex 3D mushroom models never tear apart along
 * their seams under shaders like Photon.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.materialmap.BlockMaterialMapping", remap = false)
public abstract class IrisMushroomSeamFixMixin {

    @Inject(
            method = "createBlockStateIdMap(Lit/unimi/dsi/fastutil/ints/Int2ObjectLinkedOpenHashMap;Lit/unimi/dsi/fastutil/ints/Int2ObjectLinkedOpenHashMap;)Lit/unimi/dsi/fastutil/objects/Object2IntMap;",
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private static void synota$disable3dMushroomWaving(
            @Coerce Object blockPropertiesMap,
            @Coerce Object tagPropertiesMap,
            CallbackInfoReturnable<Object2IntMap<BlockState>> cir
    ) {
        IrisMushroomSeamFix.remapWavingMushrooms(cir.getReturnValue());
    }
}
