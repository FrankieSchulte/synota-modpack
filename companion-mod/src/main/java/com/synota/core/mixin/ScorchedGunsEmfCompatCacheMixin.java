package com.synota.core.mixin;

import com.synota.core.SynotaCore;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Caches Scorched Guns' reflective lookup of Entity Model Features' legacy
 * {@code EMFAnimationEntityContext} class once instead of calling {@link Class#forName}
 * on every animated entity render frame.
 *
 * <p>On EMF 3.x (1.21.1), {@code EMFAnimationEntityContext} does not exist. Because
 * {@code OptionalClientCompat#isEntityModelFeaturesFirstPersonHand} and
 * {@code #getEntityModelFeaturesContextEntity} do not cache negative lookups, every
 * {@code EMFModelPartRoot#animate} call triggers ModLauncher's {@code TransformingClassLoader}
 * -&gt; {@code MixinProcessor#applyMixins} and allocates a {@link ClassNotFoundException}
 * stack trace (~9.0% Render thread wall in mob-dense areas, ~3.3% during flight).
 *
 * <p>Preserves 100% identical return values on both EMF 2.x (cached {@link MethodHandle}s)
 * and EMF 3.x (immediate {@code false} / {@code null} fast return).
 */
@Pseudo
@Mixin(targets = "top.ribs.scguns.client.compat.OptionalClientCompat", remap = false)
public abstract class ScorchedGunsEmfCompatCacheMixin {
    @Unique
    private static final String SYNOTA$EMF_CONTEXT_CLASS =
            "traben.entity_model_features.models.animation.EMFAnimationEntityContext";

    @Unique
    private static volatile boolean synota$resolved = false;

    @Unique
    private static MethodHandle synota$mhGetEmfEntity = null;

    @Unique
    private static MethodHandle synota$mhIsFirstPersonHand = null;

    @Shadow
    public static boolean isScorchedGunHeldByLocalPlayer() {
        return false;
    }

    @Shadow
    public static boolean isScorchedGunHeldByPlayer(Player player) {
        return false;
    }

    @Unique
    private static void synota$ensureResolved() {
        if (synota$resolved) {
            return;
        }
        synchronized (ScorchedGunsEmfCompatCacheMixin.class) {
            if (synota$resolved) {
                return;
            }
            try {
                ClassLoader loader = ScorchedGunsEmfCompatCacheMixin.class.getClassLoader();
                Class<?> ctxClass = Class.forName(SYNOTA$EMF_CONTEXT_CLASS, false, loader);
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                try {
                    synota$mhGetEmfEntity = lookup.findStatic(
                            ctxClass, "getEMFEntity", MethodType.methodType(Object.class)
                    );
                } catch (Throwable ignored) {
                    synota$mhGetEmfEntity = null;
                }
                try {
                    synota$mhIsFirstPersonHand = lookup.findStaticGetter(
                            ctxClass, "isFirstPersonHand", boolean.class
                    );
                } catch (Throwable ignored) {
                    synota$mhIsFirstPersonHand = null;
                }
                SynotaCore.LOGGER.info(
                        "[Synota] Cached Scorched Guns EMF context handles (entity={}, firstPerson={}).",
                        synota$mhGetEmfEntity != null, synota$mhIsFirstPersonHand != null
                );
            } catch (ClassNotFoundException | LinkageError ignored) {
                synota$mhGetEmfEntity = null;
                synota$mhIsFirstPersonHand = null;
                SynotaCore.LOGGER.info(
                        "[Synota] Cached absent legacy EMFAnimationEntityContext for Scorched Guns (eliminating per-frame Class.forName churn)."
                );
            } finally {
                synota$resolved = true;
            }
        }
    }

    @Inject(
            method = "getEntityModelFeaturesContextEntity()Ljava/lang/Object;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$cachedGetEmfContextEntity(CallbackInfoReturnable<Object> cir) {
        synota$ensureResolved();
        MethodHandle mh = synota$mhGetEmfEntity;
        if (mh == null) {
            cir.setReturnValue(null);
            return;
        }
        try {
            cir.setReturnValue(mh.invoke());
        } catch (Throwable ignored) {
            cir.setReturnValue(null);
        }
    }

    @Inject(
            method = "isEntityModelFeaturesFirstPersonHand()Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$cachedIsEmfFirstPersonHand(CallbackInfoReturnable<Boolean> cir) {
        synota$ensureResolved();
        MethodHandle mh = synota$mhIsFirstPersonHand;
        if (mh == null) {
            cir.setReturnValue(false);
            return;
        }
        try {
            cir.setReturnValue((boolean) mh.invoke());
        } catch (Throwable ignored) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "isScorchedGunHeldByEntityModelFeaturesContext()Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void synota$cachedIsGunHeldByEmfContext(CallbackInfoReturnable<Boolean> cir) {
        synota$ensureResolved();
        MethodHandle mh = synota$mhGetEmfEntity;
        if (mh == null) {
            cir.setReturnValue(isScorchedGunHeldByLocalPlayer());
            return;
        }
        try {
            Object entity = mh.invoke();
            if (entity instanceof Player player) {
                cir.setReturnValue(isScorchedGunHeldByPlayer(player));
                return;
            }
        } catch (Throwable ignored) {
        }
        cir.setReturnValue(isScorchedGunHeldByLocalPlayer());
    }
}
