package com.synota.core.mixin;

import com.synota.core.SynotaCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * Disables Epic Fight's climbing POV animation ({@code pov/climb.json}), which applies
 * {@code limited_view_degrees} ({@code xRot [-90, 0]}, {@code yRot [-30, 30]}) and calls
 * {@code fixFpvRotation} to forcefully snap and lock the player's camera toward ladders and vines
 * whenever brushing past or climbing them.
 *
 * <p>Third-person climbing animations and all other Epic Fight POV animations remain unaffected.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.api.client.animation.AnimationSubFileReader", remap = false)
public abstract class EpicFightNoClimbPovMixin {
    @Unique
    private static volatile Method synota$getDirectoryMethod;
    @Unique
    private static volatile Method synota$getRegistryNameMethod;

    @Inject(
            method = "readAndApply(Lyesman/epicfight/api/animation/types/StaticAnimation;Lnet/minecraft/server/packs/resources/Resource;Lyesman/epicfight/api/client/animation/AnimationSubFileReader$SubFileType;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$skipClimbPovLock(
            @Coerce Object animation,
            Resource resource,
            @Coerce Object type,
            CallbackInfo ci
    ) {
        if (animation == null || type == null) {
            return;
        }
        try {
            Method dirMethod = synota$getDirectoryMethod;
            if (dirMethod == null) {
                dirMethod = type.getClass().getMethod("getDirectory");
                synota$getDirectoryMethod = dirMethod;
            }
            Object dir = dirMethod.invoke(type);
            if (!"pov".equals(dir)) {
                return;
            }

            Method nameMethod = synota$getRegistryNameMethod;
            if (nameMethod == null) {
                nameMethod = animation.getClass().getMethod("getRegistryName");
                synota$getRegistryNameMethod = nameMethod;
            }
            Object regObj = nameMethod.invoke(animation);
            if (regObj instanceof ResourceLocation regName) {
                String path = regName.getPath();
                if ("climb".equals(path) || path.endsWith("/climb")) {
                    SynotaCore.LOGGER.info(
                            "[Synota] Disabled Epic Fight climbing POV camera lock for animation {}.",
                            regName
                    );
                    ci.cancel();
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
