package com.synota.core.mixin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.synota.core.SynotaCore;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Strips the first-person {@code "camera"} transform (and any {@code "limited_view_degrees"} lock)
 * from Epic Fight dodge and roll POV animation files ({@code pov/roll_forward.json},
 * {@code pov/roll_backward.json}, {@code pov/step_forward.json}, {@code pov/step_backward.json},
 * and any addon {@code DodgeAnimation} POV files).
 *
 * <p>This prevents the jarring first-person camera tilt, roll, pitch flip, and link-camera snap
 * during rolls/dodges while keeping first-person hand animations and third-person dodge animations
 * intact.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.api.client.animation.AnimationSubFileReader$PovAnimationDeserializer", remap = false)
public abstract class EpicFightNoDodgeCameraMixin {
    @Unique
    private static final String DODGE_ANIMATION_CLASS = "yesman.epicfight.api.animation.types.DodgeAnimation";
    @Unique
    private static volatile Method synota$getRegistryNameMethod;

    @Inject(
            method = "deserialize(Lyesman/epicfight/api/animation/types/StaticAnimation;Lcom/google/gson/JsonElement;)Lyesman/epicfight/api/client/animation/AnimationSubFileReader$PovSettings;",
            at = @At("HEAD"),
            require = 0
    )
    private void synota$stripDodgeCameraTransform(
            @Coerce Object animation,
            JsonElement json,
            CallbackInfoReturnable<?> cir
    ) {
        if (animation == null || json == null || !json.isJsonObject()) {
            return;
        }
        if (!synota$isDodgeOrRollAnimation(animation)) {
            return;
        }
        JsonObject obj = json.getAsJsonObject();
        boolean removedCamera = obj.remove("camera") != null;
        boolean removedViewLimit = obj.remove("limited_view_degrees") != null;
        if (removedCamera || removedViewLimit) {
            SynotaCore.LOGGER.info(
                    "[Synota] Stripped 1st-person camera animation from Epic Fight dodge/roll {}.",
                    synota$getAnimationId(animation)
            );
        }
    }

    @Unique
    private static boolean synota$isDodgeOrRollAnimation(Object animation) {
        Class<?> cur = animation.getClass();
        while (cur != null && cur != Object.class) {
            if (DODGE_ANIMATION_CLASS.equals(cur.getName())) {
                return true;
            }
            cur = cur.getSuperclass();
        }
        ResourceLocation id = synota$getAnimationId(animation);
        if (id != null) {
            String path = id.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("/roll") || path.startsWith("roll")
                    || path.contains("/step") || path.startsWith("step")
                    || path.contains("dodge")
                    || path.contains("phantom_ascent")
                    || path.contains("shadow_step")
                    || path.contains("ender_step")) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private static ResourceLocation synota$getAnimationId(Object animation) {
        try {
            Method m = synota$getRegistryNameMethod;
            if (m == null) {
                m = animation.getClass().getMethod("getRegistryName");
                synota$getRegistryNameMethod = m;
            }
            Object res = m.invoke(animation);
            return (res instanceof ResourceLocation rl) ? rl : null;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
