package com.synota.core.perf;

import com.synota.core.SynotaCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.function.Supplier;

/**
 * Zero-allocation fast path for Enigmatic Legacy+'s {@code AnnihilatingSword$Events#onTick}.
 *
 * <p>Upstream unconditionally calls {@code living.getData(ENIGMATIC_DATA)}, allocates a fresh
 * {@code ImmutableMultimap} + {@code ResourceLocation} + {@code AttributeModifier} via
 * {@code getAttackSpeedBonus()}, and invokes {@code AttributeMap#removeAttributeModifiers} on
 * EVERY living entity on EVERY server tick — even when the entity has no {@code EnigmaticData},
 * {@code annihilatingTick == 0}, and no {@code annihilating_boost} attribute modifier.
 *
 * <p>This fast path skips {@code onTick} in O(1) whenever none of the active conditions hold,
 * while letting the original method run whenever {@code annihilatingTick > 0}, the boost modifier
 * is still present (to remove it on expiry), or a player has an active annihilation sweep.
 */
public final class SynotaEnigmaticFastPath {
    private static final ResourceLocation ANNIHILATING_BOOST_ID =
            ResourceLocation.fromNamespaceAndPath("enigmaticlegacyplus", "annihilating_boost");

    private static volatile boolean bridgeInitialized = false;
    private static volatile boolean bridgeAvailable = false;
    private static Supplier<?> enigmaticDataSupplier;
    private static volatile AttachmentType<?> enigmaticDataAttachment;
    private static MethodHandle mhGetAnnihilatingTick;
    private static MethodHandle mhGetAnnihilationSweepData;

    private SynotaEnigmaticFastPath() {}

    public static boolean shouldSkipAnnihilatingTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity living)) {
            return true;
        }
        if (living.level().isClientSide()) {
            return true;
        }

        AttachmentType<?> attachment = resolveAttachment();
        if (attachment == null) {
            return false;
        }

        // Fast path for mobs without EnigmaticData attached (avoids lazily instantiating EnigmaticData)
        if (!living.hasData(attachment)) {
            return !living.getAttributes().hasModifier(Attributes.ATTACK_SPEED, ANNIHILATING_BOOST_ID);
        }

        try {
            Object data = living.getData(attachment);
            if (data == null) {
                return !living.getAttributes().hasModifier(Attributes.ATTACK_SPEED, ANNIHILATING_BOOST_ID);
            }
            int annihilatingTick = (int) mhGetAnnihilatingTick.invoke(data);
            if (annihilatingTick > 0) {
                return false;
            }
            if (living.getAttributes().hasModifier(Attributes.ATTACK_SPEED, ANNIHILATING_BOOST_ID)) {
                return false;
            }
            if (living instanceof Player) {
                int[] sweep = (int[]) mhGetAnnihilationSweepData.invoke(data);
                if (sweep != null && sweep.length == 3 && sweep[1] > 0) {
                    return false;
                }
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static AttachmentType<?> resolveAttachment() {
        AttachmentType<?> cached = enigmaticDataAttachment;
        if (cached != null) {
            return cached;
        }
        ensureBridge();
        if (!bridgeAvailable || enigmaticDataSupplier == null) {
            return null;
        }
        try {
            Object val = enigmaticDataSupplier.get();
            if (val instanceof AttachmentType<?> type) {
                enigmaticDataAttachment = type;
                return type;
            }
        } catch (Throwable ignored) {
            // Attachment registry not yet bound; fail open and retry on next tick
        }
        return null;
    }

    private static void ensureBridge() {
        if (bridgeInitialized) {
            return;
        }
        synchronized (SynotaEnigmaticFastPath.class) {
            if (bridgeInitialized) {
                return;
            }
            try {
                Class<?> attachmentsCls = Class.forName("auviotre.enigmatic.legacy.registries.EnigmaticAttachments");
                Class<?> dataCls = Class.forName("auviotre.enigmatic.legacy.contents.attachement.EnigmaticData");
                Field dataField = attachmentsCls.getField("ENIGMATIC_DATA");
                Object supplier = dataField.get(null);
                if (supplier instanceof Supplier<?> sup) {
                    MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                    mhGetAnnihilatingTick = lookup.findVirtual(
                            dataCls, "getAnnihilatingTick", MethodType.methodType(int.class));
                    mhGetAnnihilationSweepData = lookup.findVirtual(
                            dataCls, "getAnnihilationSweepData", MethodType.methodType(int[].class));
                    enigmaticDataSupplier = sup;
                    bridgeAvailable = true;
                    SynotaCore.LOGGER.info("[Synota] Enigmatic Legacy AnnihilatingSword tick fast path active.");
                }
            } catch (Throwable t) {
                bridgeAvailable = false;
                SynotaCore.LOGGER.debug("[Synota] Enigmatic AnnihilatingSword fast path inactive: {}", t.getMessage());
            } finally {
                bridgeInitialized = true;
            }
        }
    }
}
