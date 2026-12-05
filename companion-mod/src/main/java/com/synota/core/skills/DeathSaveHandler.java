package com.synota.core.skills;

import com.synota.core.SynotaCore;
import com.synota.core.compat.PlayerReviveWaterFix;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Runs lethal-damage saves (Totem of Undying + Undying Resolve perk) BEFORE PlayerRevive knocks the
 * player down. PlayerRevive cancels {@code LivingDeathEvent} at HIGHEST priority to start bleeding,
 * so anything listening on the death event only fired after the player fully bled out.
 * <p>
 * This hooks {@link LivingDamageEvent.Pre} at LOWEST priority (after every other damage modifier),
 * detects damage that would kill the player, and resolves the save before health ever hits zero.
 */
public final class DeathSaveHandler {

    private static volatile boolean curiosChecked = false;
    private static Method getCuriosInventory;
    private static Method findFirstCurio;
    private static Method slotResultStack;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLethalDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (sp.isCreative() || sp.isSpectator() || !sp.isAlive()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        // Already downed: let PlayerRevive's bleed-out flow run untouched
        if (PlayerReviveWaterFix.isPlayerBleeding(sp)) return;

        float damage = event.getContainer().getNewDamage();
        if (damage < sp.getHealth()) return;

        if (tryConsumeTotem(sp)) {
            event.getContainer().setNewDamage(0.0f);
            applyTotemEffects(sp);
            return;
        }

        if (tryUndyingResolve(sp)) {
            event.getContainer().setNewDamage(0.0f);
        }
    }

    // ------------------------------------------------------------------
    // Totem of Undying (hands first, then Curios charm/totem slots)
    // ------------------------------------------------------------------
    private boolean tryConsumeTotem(ServerPlayer sp) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = sp.getItemInHand(hand);
            if (held.is(Items.TOTEM_OF_UNDYING)) {
                held.shrink(1);
                return true;
            }
        }
        ItemStack curio = findCurio(sp, Items.TOTEM_OF_UNDYING);
        if (curio != null && !curio.isEmpty()) {
            curio.shrink(1);
            return true;
        }
        return false;
    }

    private void applyTotemEffects(ServerPlayer sp) {
        sp.awardStat(Stats.ITEM_USED.get(Items.TOTEM_OF_UNDYING));
        sp.setHealth(1.0f);
        sp.removeAllEffects();
        sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        sp.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        sp.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        // Entity event 35 = vanilla totem pop animation + sound on the client
        sp.level().broadcastEntityEvent(sp, (byte) 35);
    }

    // ------------------------------------------------------------------
    // Undying Resolve (Defense Legendary perk)
    // ------------------------------------------------------------------
    private boolean tryUndyingResolve(ServerPlayer sp) {
        PlayerSkillData data = PlayerSkillData.load(sp);
        int rank = data.getPerkRank("def_leg_undying_resolve");
        if (rank <= 0) return false;
        long nowMs = System.currentTimeMillis();
        if (nowMs < data.getUndyingCooldownUntilMs()) return false;

        long cdMs = (330L - rank * 30L) * 1000L;
        data.setUndyingCooldownUntilMs(nowMs + cdMs);
        PlayerSkillData.save(sp, data);

        sp.setHealth(Math.max(sp.getHealth(), 4.0f));
        sp.setAbsorptionAmount(Math.max(sp.getAbsorptionAmount(), 6.0f));
        sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50, 2));
        sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 1));
        sp.serverLevel().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40, 0.5, 0.8, 0.5, 0.35);
        sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
        sp.displayClientMessage(Component.literal("§6✦ Undying Resolve saved you from death!"), true);
        return true;
    }

    // ------------------------------------------------------------------
    // Curios reflection (soft dependency)
    // ------------------------------------------------------------------
    private static ItemStack findCurio(ServerPlayer sp, Item item) {
        if (!ModList.get().isLoaded("curios")) return null;
        if (!curiosChecked) {
            synchronized (DeathSaveHandler.class) {
                if (!curiosChecked) {
                    try {
                        Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
                        Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
                        Class<?> slotResult = Class.forName("top.theillusivec4.curios.api.SlotResult");
                        getCuriosInventory = api.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class);
                        findFirstCurio = handler.getMethod("findFirstCurio", Item.class);
                        slotResultStack = slotResult.getMethod("stack");
                    } catch (Throwable t) {
                        SynotaCore.LOGGER.debug("Curios totem lookup unavailable: {}", t.toString());
                    }
                    curiosChecked = true;
                }
            }
        }
        if (getCuriosInventory == null) return null;
        try {
            Object inv = getCuriosInventory.invoke(null, sp);
            if (!(inv instanceof Optional<?> opt) || opt.isEmpty()) return null;
            Object found = findFirstCurio.invoke(opt.get(), item);
            if (!(found instanceof Optional<?> res) || res.isEmpty()) return null;
            Object stack = slotResultStack.invoke(res.get());
            return stack instanceof ItemStack is ? is : null;
        } catch (Throwable t) {
            return null;
        }
    }
}
