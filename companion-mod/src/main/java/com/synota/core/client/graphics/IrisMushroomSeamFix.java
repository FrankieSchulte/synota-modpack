package com.synota.core.client.graphics;

import com.synota.core.SynotaCore;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;

/**
 * Prevents shader waving-plant vertex displacement from tearing apart 3D multi-box mushroom models
 * (such as Reimagined's 3D {@code red_mushroom} and {@code brown_mushroom} caps and stems).
 *
 * <p>Shaders like Photon map small mushrooms into their waving 2D cross-plane small-plant material
 * ({@code block.10002}), which displaces vertices where {@code uv.y < mc_midTexCoord.y}. On a
 * multi-element 3D cube model, that moves half of each horizontal cap face and the top of each side
 * face independently, opening visible gaps along every seam. Remapping waving mushroom states to the
 * shaderpack's own non-waving mushroom-cap material ({@code block.10014} in Photon — strong SSS,
 * zero vertex displacement) keeps 3D mushroom models completely airtight while preserving their
 * subsurface scattering.
 */
public final class IrisMushroomSeamFix {

    private IrisMushroomSeamFix() {}

    public static void remapWavingMushrooms(Object2IntMap<BlockState> map) {
        if (map == null || map.isEmpty()) {
            return;
        }

        int shortGrassId = map.getInt(Blocks.SHORT_GRASS.defaultBlockState());
        int dandelionId = map.getInt(Blocks.DANDELION.defaultBlockState());
        if (shortGrassId < 0 && dandelionId < 0) {
            return;
        }

        int redCapId = map.getInt(Blocks.RED_MUSHROOM_BLOCK.defaultBlockState());
        int brownCapId = map.getInt(Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState());
        int safeTargetId = resolveSafeTargetId(redCapId, brownCapId, shortGrassId, dandelionId);

        int remapped = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
            if (!isMushroomOrFungusPath(key.getPath())) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                int currentId = map.getInt(state);
                if (isWavingPlantId(currentId, shortGrassId, dandelionId)) {
                    if (safeTargetId >= 0) {
                        map.put(state, safeTargetId);
                    } else {
                        map.removeInt(state);
                    }
                    remapped++;
                }
            }
        }

        if (remapped > 0) {
            SynotaCore.LOGGER.info(
                    "[Synota] Disabled waving vertex displacement on {} mushroom/fungus block state(s) (remapped to material ID {}) to prevent 3D model seams.",
                    remapped,
                    safeTargetId
            );
        }
    }

    static boolean isMushroomOrFungusPath(String registryPath) {
        if (registryPath == null || registryPath.isEmpty()) {
            return false;
        }
        String lower = registryPath.toLowerCase(Locale.ROOT);
        return lower.contains("mushroom") || lower.contains("fungus");
    }

    static boolean isWavingPlantId(int currentId, int shortGrassId, int dandelionId) {
        if (currentId < 0) {
            return false;
        }
        return (shortGrassId >= 0 && currentId == shortGrassId)
                || (dandelionId >= 0 && currentId == dandelionId);
    }

    static int resolveSafeTargetId(int redCapId, int brownCapId, int shortGrassId, int dandelionId) {
        if (redCapId >= 0 && !isWavingPlantId(redCapId, shortGrassId, dandelionId)) {
            return redCapId;
        }
        if (brownCapId >= 0 && !isWavingPlantId(brownCapId, shortGrassId, dandelionId)) {
            return brownCapId;
        }
        return -1;
    }
}
