package com.synota.core.combat;

import com.synota.core.SynotaCore;
import com.synota.core.progression.CoopBossLootHandler;
import com.synota.core.progression.ProgressionSyncHandler;
import com.synota.core.skills.WeaponClassifier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;

/**
 * Applies Synota's DPS-driven item attribute rebalances (melee damage/speed, armor defense/toughness/KB res),
 * ranged firearm damage scale multipliers (anti-weapon-swap projectile stamping), dynamic weapon caps,
 * curated boss HP/armor/damage hardening, and airtight boss mount anti-cheese cleanly at runtime.
 */
public final class GearBalanceHandler {
    private static final ResourceLocation MELEE_DMG_ID   = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "weapon_balance_dmg");
    private static final ResourceLocation MELEE_SPD_ID   = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "weapon_balance_spd");
    private static final ResourceLocation BOSS_HP_ID     = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "boss_hp_balance");
    private static final ResourceLocation BOSS_ARMOR_ID  = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "boss_armor_balance");

    private static final String NBT_BOSS_HP_TUNED = "synota_boss_hp_tuned_v4";
    private static final String NBT_GUN_SCALE     = "synota_gun_scale";

    private static volatile boolean scgunsProjReflectInit = false;
    private static volatile Class<?> scgunsProjClass = null;
    private static volatile Method scgunsProjGetWeapon = null;
    private static volatile Method scgunsProjGetShooter = null;

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        Item item = stack.getItem();
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(item);
        String id = rl.toString();

        // Preserve Tier 5 Convergence Apex gear (Modern Industrialization + Extended Industrialization Quantum) untouched
        if (id.startsWith("modern_industrialization:quantum_")
                || id.startsWith("extended_industrialization:nano_quantum_")) {
            return;
        }

        List<ItemAttributeModifiers.Entry> existing = event.getModifiers();

        // 1. Melee Weapon Stat Rebalance (MAINHAND)
        CombatBalanceTable.MeleeOverride mo = CombatBalanceTable.MELEE_OVERRIDES.get(id);
        if (mo != null) {
            // Uncharged Extended Industrialization electric tools clear their modifiers at normal priority;
            // never re-inject melee damage/speed onto a depleted battery tool.
            boolean isUnchargedEiElectricTool = id.startsWith("extended_industrialization:")
                    && sumAdditions(existing, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) <= 0.01;
            if (!isUnchargedEiElectricTool && !Double.isNaN(mo.targetTotalDamage())) {
                double curTotal = 1.0 + sumAdditions(existing, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND);
                double delta = mo.targetTotalDamage() - curTotal;
                if (Math.abs(delta) > 0.01) {
                    event.addModifier(
                            Attributes.ATTACK_DAMAGE,
                            new AttributeModifier(MELEE_DMG_ID, delta, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND
                    );
                }
            }
            if (!isUnchargedEiElectricTool && !Double.isNaN(mo.targetAttackSpeed())) {
                double curSpeed = 4.0 + sumAdditions(existing, Attributes.ATTACK_SPEED, EquipmentSlot.MAINHAND);
                double delta = mo.targetAttackSpeed() - curSpeed;
                if (Math.abs(delta) > 0.005) {
                    event.addModifier(
                            Attributes.ATTACK_SPEED,
                            new AttributeModifier(MELEE_SPD_ID, delta, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND
                    );
                }
            }
        }

        // 2. Armor Piece Stat Rebalance (Matching EquipmentSlot)
        if (item instanceof ArmorItem armorItem) {
            CombatBalanceTable.ArmorPieceTarget at = CombatBalanceTable.ARMOR_OVERRIDES.get(id);
            if (at != null) {
                EquipmentSlot slot = armorItem.getEquipmentSlot();
                EquipmentSlotGroup slotGroup = EquipmentSlotGroup.bySlot(slot);

                double curArmor = sumAdditions(existing, Attributes.ARMOR, slot);
                double armorDelta = at.armor() - curArmor;
                if (Math.abs(armorDelta) > 0.01) {
                    event.addModifier(
                            Attributes.ARMOR,
                            new AttributeModifier(slotModId("armor_balance_def", slot), armorDelta, AttributeModifier.Operation.ADD_VALUE),
                            slotGroup
                    );
                }

                double curTough = sumAdditions(existing, Attributes.ARMOR_TOUGHNESS, slot);
                double toughDelta = at.toughness() - curTough;
                if (Math.abs(toughDelta) > 0.01) {
                    event.addModifier(
                            Attributes.ARMOR_TOUGHNESS,
                            new AttributeModifier(slotModId("armor_balance_tgh", slot), toughDelta, AttributeModifier.Operation.ADD_VALUE),
                            slotGroup
                    );
                }

                double curKb = sumAdditions(existing, Attributes.KNOCKBACK_RESISTANCE, slot);
                double kbDelta = at.knockbackRes() - curKb;
                if (Math.abs(kbDelta) > 0.005) {
                    event.addModifier(
                            Attributes.KNOCKBACK_RESISTANCE,
                            new AttributeModifier(slotModId("armor_balance_kbr", slot), kbDelta, AttributeModifier.Operation.ADD_VALUE),
                            slotGroup
                    );
                }
            }
        }
    }

    /**
     * Airtight boss anti-cheese: cancels any attempt to seat a progression boss inside a boat,
     * minecart, or modded vehicle even after the boss has already spawned.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBossMount(EntityMountEvent event) {
        if (!event.isMounting()) return;
        if (event.getEntityMounting() instanceof Mob mob && CoopBossLootHandler.isBoss(mob)) {
            event.setCanceled(true);
        }
    }

    /**
     * Applies firearm / ranged weapon damage scale multipliers (reading the projectile-stamped scale
     * first so hotbar-swapping mid-flight cannot bypass gun scaling), enforces tier caps on dynamic
     * FE/NBT weapons (Meka-Tool, Infinity Hammer, over-graded Silent Gear), and applies Synota's
     * per-tier boss outgoing damage hardening.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRangedDamageRebalance(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getNewDamage() <= 0.0f) return;

        Entity attacker = event.getSource().getEntity();

        // 1. Boss Outgoing Damage Tuning (per-boss Tier 1 anti-oneshot overrides + Tier 2-5 hardening)
        if (attacker instanceof Mob boss && CoopBossLootHandler.isBoss(boss) && event.getEntity() instanceof ServerPlayer) {
            ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(boss.getType());
            String fullId = typeId.toString();
            int tier = CoopBossLootHandler.CURATED_BOSS_TIERS.getOrDefault(fullId, 2);
            double dmgMult = CombatBalanceTable.bossDamageMultiplier(fullId, tier);
            if (Math.abs(dmgMult - 1.0) > 0.001) {
                event.setNewDamage((float) (event.getNewDamage() * dmgMult));
            }
            return;
        }

        if (!(attacker instanceof ServerPlayer player)) return;

        // 2. Cap runaway dynamic-NBT/FE melee weapons (Meka-Tool, Infinity Hammer, over-graded Silent Gear)
        Entity direct = event.getSource().getDirectEntity();
        if (direct == player) {
            ItemStack main = player.getMainHandItem();
            if (!main.isEmpty()) {
                ResourceLocation rl = BuiltInRegistries.ITEM.getKey(main.getItem());
                String itemId = rl.toString();
                if ("mekanism:meka_tool".equals(itemId) || "industrialforegoing:infinity_hammer".equals(itemId)) {
                    // Cap raw pre-skill hit damage inside Tier 4 envelope (~26 raw -> scales cleanly with perks/enchants)
                    float maxHit = 24.0f;
                    if (event.getNewDamage() > maxHit) {
                        event.setNewDamage(maxHit);
                    }
                } else if ("silentgear".equals(rl.getNamespace())) {
                    int partyTier = ProgressionSyncHandler.getPartyTier(player);
                    float maxSgearHit = switch (partyTier) {
                        case 0 -> 10.0f;
                        case 1 -> 15.0f;
                        case 2 -> 21.0f;
                        case 3 -> 28.0f;
                        default -> 38.0f;
                    };
                    if (event.getNewDamage() > maxSgearHit) {
                        event.setNewDamage(maxSgearHit);
                    }
                }
            }
        }

        // 3. Ranged/Firearm Scaling: check projectile-stamped scale FIRST (anti-hotbar-swap exploit!)
        if (direct != null && direct != player) {
            if (direct.getPersistentData().contains(NBT_GUN_SCALE)) {
                float stamped = direct.getPersistentData().getFloat(NBT_GUN_SCALE);
                if (stamped > 0.0f && Math.abs(stamped - 1.0f) > 0.005f) {
                    event.setNewDamage(event.getNewDamage() * stamped);
                }
                return;
            }
            // Fallback for Scorched Guns ProjectileEntity (extends Entity, NOT Projectile): inspect its carried weapon stack directly
            ItemStack projWeapon = extractScorchedGunWeapon(direct);
            if (projWeapon != null && !projWeapon.isEmpty()) {
                CombatBalanceTable.RangedProfile projProfile = resolveHeldRangedProfile(projWeapon);
                if (projProfile != null && Math.abs(projProfile.damageScaleMult() - 1.0) > 0.005) {
                    event.setNewDamage((float) (event.getNewDamage() * projProfile.damageScaleMult()));
                }
                return;
            }
        }

        // Only scale indirect/projectile hits or Scorched Guns beam/bullet damage (never bayonet/melee swings with a gun)
        if (direct == player) {
            String msgId = event.getSource().getMsgId() == null ? "" : event.getSource().getMsgId().toLowerCase(Locale.ROOT);
            boolean isGunBeam = msgId.contains("bullet") || msgId.contains("beam")
                    || msgId.contains("laser") || msgId.contains("scguns");
            if (!isGunBeam) {
                return;
            }
        }

        ItemStack held = player.getMainHandItem();
        CombatBalanceTable.RangedProfile profile = resolveHeldRangedProfile(held);
        if (profile == null) {
            profile = resolveHeldRangedProfile(player.getOffhandItem());
        }
        if (profile != null && Math.abs(profile.damageScaleMult() - 1.0) > 0.005) {
            event.setNewDamage((float) (event.getNewDamage() * profile.damageScaleMult()));
        }
    }

    /**
     * Stamps Scorched Guns / ranged projectile damage scale at spawn time (closing the hotbar-swap bypass)
     * and applies curated Tier-aligned Max HP + Armor hardening to bosses on spawn.
     */
    @SubscribeEvent
    public void onBossJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity entity = event.getEntity();

        // 1. Stamp projectile scale immediately on spawn so weapon-swapping mid-flight cannot bypass gun balance.
        //    Handles both vanilla/modded Projectile subclasses AND Scorched Guns ProjectileEntity (which extends Entity directly!).
        if (entity instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer shooter) {
            ResourceLocation projId = BuiltInRegistries.ENTITY_TYPE.getKey(proj.getType());
            if ("scguns".equals(projId.getNamespace()) || WeaponClassifier.isScorchedGun(shooter.getMainHandItem().getItem())
                    || WeaponClassifier.isScorchedGun(shooter.getOffhandItem().getItem())) {
                CombatBalanceTable.RangedProfile profile = resolveHeldRangedProfile(shooter.getMainHandItem());
                if (profile == null) {
                    profile = resolveHeldRangedProfile(shooter.getOffhandItem());
                }
                if (profile != null && Math.abs(profile.damageScaleMult() - 1.0) > 0.005) {
                    proj.getPersistentData().putFloat(NBT_GUN_SCALE, (float) profile.damageScaleMult());
                }
            }
            return;
        }
        ResourceLocation entityTypeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if ("scguns".equals(entityTypeId.getNamespace()) && !(entity instanceof Mob)) {
            ItemStack firedWeapon = extractScorchedGunWeapon(entity);
            CombatBalanceTable.RangedProfile profile = (firedWeapon != null && !firedWeapon.isEmpty())
                    ? resolveHeldRangedProfile(firedWeapon)
                    : null;
            if (profile == null) {
                Entity shooter = extractScorchedGunShooter(entity);
                if (shooter instanceof ServerPlayer sp) {
                    profile = resolveHeldRangedProfile(sp.getMainHandItem());
                    if (profile == null) {
                        profile = resolveHeldRangedProfile(sp.getOffhandItem());
                    }
                }
            }
            if (profile != null && Math.abs(profile.damageScaleMult() - 1.0) > 0.005) {
                entity.getPersistentData().putFloat(NBT_GUN_SCALE, (float) profile.damageScaleMult());
            }
            return;
        }

        if (!(entity instanceof Mob mob)) return;

        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        String fullId = typeId.toString();
        Double targetHp = CombatBalanceTable.BOSS_TARGET_MAX_HP.get(fullId);
        boolean isBossMob = targetHp != null || CoopBossLootHandler.isBoss(mob);
        if (!isBossMob) return;

        CompoundTag pd = mob.getPersistentData();
        if (pd.getBoolean(NBT_BOSS_HP_TUNED)) return;
        pd.putBoolean(NBT_BOSS_HP_TUNED, true);

        // Apply curated Max HP override when configured
        if (targetHp != null && targetHp > 0.0) {
            AttributeInstance maxHp = mob.getAttribute(Attributes.MAX_HEALTH);
            if (maxHp != null) {
                float prevMax = mob.getMaxHealth();
                boolean wasFull = mob.getHealth() >= prevMax - 1.0f;
                float healthRatio = prevMax > 0.0f ? Math.min(1.0f, mob.getHealth() / prevMax) : 1.0f;

                if (maxHp.hasModifier(BOSS_HP_ID)) {
                    maxHp.removeModifier(BOSS_HP_ID);
                }

                double base = maxHp.getBaseValue();
                double delta = targetHp - base;
                if (Math.abs(delta) > 1.0) {
                    maxHp.addPermanentModifier(new AttributeModifier(
                            BOSS_HP_ID, delta, AttributeModifier.Operation.ADD_VALUE));
                }

                float newMax = mob.getMaxHealth();
                if (wasFull || mob.getHealth() > newMax) {
                    mob.setHealth(newMax);
                } else if (Math.abs(newMax - prevMax) > 1.0f && mob.isAlive()) {
                    mob.setHealth(Math.max(1.0f, Math.min(newMax, healthRatio * newMax)));
                }
            }
        }

        // Apply tier-scaled bonus boss armor so high-DPS players need armor shred / upgrades to melt bosses
        int bossTier = CoopBossLootHandler.CURATED_BOSS_TIERS.getOrDefault(fullId, 0);
        if (bossTier > 0) {
            double bonusArmor = CombatBalanceTable.bossBonusArmorForTier(bossTier);
            AttributeInstance armorAttr = mob.getAttribute(Attributes.ARMOR);
            if (armorAttr != null && bonusArmor > 0.0) {
                if (armorAttr.hasModifier(BOSS_ARMOR_ID)) {
                    armorAttr.removeModifier(BOSS_ARMOR_ID);
                }
                armorAttr.addPermanentModifier(new AttributeModifier(
                        BOSS_ARMOR_ID, bonusArmor, AttributeModifier.Operation.ADD_VALUE));
            }
        }
    }

    private static void initScorchedGunProjReflection() {
        if (scgunsProjReflectInit) return;
        scgunsProjReflectInit = true;
        try {
            Class<?> cls = Class.forName("top.ribs.scguns.entity.projectile.ProjectileEntity");
            scgunsProjClass = cls;
            scgunsProjGetWeapon = cls.getMethod("getWeapon");
            scgunsProjGetShooter = cls.getMethod("getShooter");
        } catch (Throwable ignored) {
            scgunsProjClass = null;
            scgunsProjGetWeapon = null;
            scgunsProjGetShooter = null;
        }
    }

    private static ItemStack extractScorchedGunWeapon(Entity entity) {
        initScorchedGunProjReflection();
        if (scgunsProjClass == null || scgunsProjGetWeapon == null || !scgunsProjClass.isInstance(entity)) {
            return null;
        }
        try {
            Object res = scgunsProjGetWeapon.invoke(entity);
            return (res instanceof ItemStack stack) ? stack : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Entity extractScorchedGunShooter(Entity entity) {
        initScorchedGunProjReflection();
        if (scgunsProjClass == null || scgunsProjGetShooter == null || !scgunsProjClass.isInstance(entity)) {
            return null;
        }
        try {
            Object res = scgunsProjGetShooter.invoke(entity);
            return (res instanceof Entity e) ? e : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static CombatBalanceTable.RangedProfile resolveHeldRangedProfile(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation rl = BuiltInRegistries.ITEM.getKey(stack.getItem());
        CombatBalanceTable.RangedProfile explicit = CombatBalanceTable.RANGED_PROFILES.get(rl.toString());
        if (explicit != null) return explicit;
        if (WeaponClassifier.isScorchedGun(stack.getItem())) {
            return WeaponDpsCalculator.resolveScorchedGunProfile(stack);
        }
        return null;
    }

    private static double sumAdditions(
            List<ItemAttributeModifiers.Entry> entries,
            Holder<Attribute> attribute,
            EquipmentSlot slot
    ) {
        if (entries == null || entries.isEmpty()) return 0.0;
        double sum = 0.0;
        for (ItemAttributeModifiers.Entry entry : entries) {
            if (entry.attribute().equals(attribute)
                    && entry.slot().test(slot)
                    && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                sum += entry.modifier().amount();
            }
        }
        return sum;
    }

    private static ResourceLocation slotModId(String prefix, EquipmentSlot slot) {
        return ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, prefix + "_" + slot.getName());
    }
}
