package com.synota.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;
import java.util.Set;

/**
 * Aligns modded hunger/health/armor HUD overlays with Raised's hotbar offset.
 *
 * <p>Raised shifts vanilla hotbar &amp; status bars ({@code minecraft:food_level},
 * {@code minecraft:player_health}, {@code minecraft:armor_level}, etc.) up by 2 pixels via the
 * {@code minecraft:hotbar} group, but registers non-vanilla HUD layers individually with 0 offset,
 * causing AppleSkin's saturation &amp; food-restoration outlines (and Farmer's Delight / Brewin'
 * and Chewin' / Overflowing Bars overlays) to render 2 pixels too low.
 *
 * <p>When a player has not manually placed one of these layers into a custom Raised group, it
 * inherits {@code minecraft:hotbar}'s exact X/Y translation automatically.
 */
@Pseudo
@Mixin(targets = "dev.yurisuika.raised.util.Translate", remap = false)
public abstract class RaisedHudLayerSyncMixin {
    @Unique
    private static final String SYNOTA$HOTBAR_LAYER = "minecraft:hotbar";

    @Unique
    private static final Set<String> SYNOTA$HOTBAR_ATTACHED_LAYERS = Set.of(
            "appleskin:exhaustion_level",
            "appleskin:saturation_level",
            "appleskin:hunger_restored",
            "appleskin:health_restored",
            "farmersdelight:nourishment",
            "farmersdelight:comfort",
            "brewinandchewin:intoxication",
            "brewinandchewin:tipsy",
            "overflowingbars:toughness_level"
    );

    @Shadow
    public static List<String> findGroupsWithLayer(String layer) {
        throw new AssertionError();
    }

    @ModifyVariable(
            method = {
                    "getX(Ljava/lang/String;)I",
                    "getY(Ljava/lang/String;)I"
            },
            at = @At("HEAD"),
            argsOnly = true,
            require = 0
    )
    private static String synota$inheritHotbarGroupForStatusOverlays(String layer) {
        if (layer != null && SYNOTA$HOTBAR_ATTACHED_LAYERS.contains(layer)) {
            List<String> explicitGroups = findGroupsWithLayer(layer);
            if (explicitGroups == null || explicitGroups.isEmpty()) {
                return SYNOTA$HOTBAR_LAYER;
            }
        }
        return layer;
    }
}
