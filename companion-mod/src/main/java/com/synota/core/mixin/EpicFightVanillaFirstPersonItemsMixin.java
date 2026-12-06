package com.synota.core.mixin;

import com.synota.core.client.EpicFightNonCombatHelper;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets Scorched Guns firearms (musket, pistols, rifles, shotguns, animated guns, etc.) and Orbital
 * Railgun use vanilla {@code ItemInHandRenderer} / {@code RenderHandEvent} instead of Epic Fight's
 * animated {@code FirstPersonRenderer}.
 *
 * <p>Epic Fight's {@code epicfight$renderHand} cancels {@code RenderHandEvent} when
 * {@code first_person_model = true}, which prevents Scorched Guns' {@code GunRenderingHandler} from
 * rendering the gun model, ADS aiming, reload animation, and muzzle flash in first person.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.RenderEngine", remap = false)
public abstract class EpicFightVanillaFirstPersonItemsMixin {

    @Inject(
            method = "epicfight$renderHand(Lnet/neoforged/neoforge/client/event/RenderHandEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void synota$allowCustomFirstPersonGunRendering(RenderHandEvent event, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && EpicFightNonCombatHelper.shouldUseVanillaFirstPersonHand(mc.player)) {
            ci.cancel();
        }
    }
}
