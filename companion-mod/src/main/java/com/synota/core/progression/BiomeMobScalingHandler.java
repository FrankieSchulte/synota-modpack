package com.synota.core.progression;

import com.synota.core.SynotaCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.Map;
import java.util.Set;

/**
 * Stamps `synota_biome_tier` (0..5) onto newly spawned hostile mobs based on the higher of the
 * spawn biome's Frontier Tier and any containing dungeon's Structure Tier (including 1.21 Trial
 * Chambers and #synota:tier_1..4 structure tags; used by KubeJS tiered mob coin/XP drops) and
 * applies deterministic permanent AttributeModifiers for Tier 1..5 hostile mobs while skipping
 * curated bosses.
 */
public final class BiomeMobScalingHandler {
    public static final String NBT_BIOME_TIER = "synota_biome_tier";
    public static final String NBT_STRUCTURE_SCALED = "synota_structure_scaled";

    private static final TagKey<EntityType<?>> C_BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
    private static final TagKey<EntityType<?>> FORGE_BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("forge", "bosses"));

    private static final Set<String> BOSS_NAMESPACES = Set.of(
            "cataclysm",
            "bosses_of_mass_destruction",
            "block_factorys_bosses"
    );

    private static final Set<String> CURATED_BOSS_IDS = Set.of(
            "minecraft:ender_dragon",
            "minecraft:wither",
            "minecraft:warden",
            "minecraft:elder_guardian",
            "hybrid_aquatic:karkinos",
            "mowziesmobs:ferrous_wroughtnaut",
            "mowziesmobs:frostmaw",
            "mowziesmobs:umvuthi",
            "mowziesmobs:sculptor",
            "aether:slider",
            "aether:valkyrie_queen",
            "aether:sun_spirit",
            "deep_aether:eots_controller",
            "irons_spellbooks:dead_king",
            "eternal_starlight:the_gatekeeper",
            "eternal_starlight:starlight_golem",
            "eternal_starlight:lunar_monstrosity",
            "eternal_starlight:permafrost",
            "eternal_starlight:solar_creeper",
            "born_in_chaos_v1:lord_pumpkinhead",
            "born_in_chaos_v1:lord_the_headless",
            "born_in_chaos_v1:krampus",
            "born_in_chaos_v1:sir_pumpkinhead",
            "born_in_chaos_v1:nightmare_stalker",
            "born_in_chaos_v1:missioner",
            "born_in_chaos_v1:lifestealer",
            "born_in_chaos_v1:lifestealer_true_form",
            "born_in_chaos_v1:supreme_bonescaller",
            "wom:saulomonk",
            "wom:lupus_rex",
            "wom:evil_skeleton",
            "wom:lycanth"
    );

    private static final ResourceLocation MOD_HEALTH_ID = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "biome_tier_health");
    private static final ResourceLocation MOD_DAMAGE_ID = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "biome_tier_damage");
    private static final ResourceLocation MOD_ARMOR_ID = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "biome_tier_armor");
    private static final ResourceLocation MOD_KB_RES_ID = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "biome_tier_kb_res");
    private static final ResourceLocation MOD_SPEED_ID = ResourceLocation.fromNamespaceAndPath(SynotaCore.MOD_ID, "biome_tier_speed");

    // Index 0..5 -> Tier 0..5 scaling tables
    private static final double[] HEALTH_MULT = {0.00, 0.25, 0.65, 1.25, 2.10, 3.00};
    private static final double[] DAMAGE_MULT = {0.00, 0.15, 0.35, 0.65, 1.05, 1.50};
    private static final double[] ARMOR_ADD = {0.0, 0.0, 2.0, 4.0, 6.0, 8.0};
    private static final double[] KB_RES_ADD = {0.00, 0.00, 0.00, 0.10, 0.20, 0.30};
    private static final double[] SPEED_MULT = {0.00, 0.00, 0.00, 0.00, 0.06, 0.10};

    /** Aggressive non-Enemy predators (e.g., Hybrid Aquatic sharks/jellyfish) excluded from peaceful Tier 0 waters. */
    private static final Set<String> TIER_0_BLOCKED_PREDATORS = Set.of(
            "hybrid_aquatic:bull_shark",
            "hybrid_aquatic:great_white_shark",
            "hybrid_aquatic:hammerhead_shark",
            "hybrid_aquatic:sand_tiger_shark",
            "hybrid_aquatic:thresher_shark",
            "hybrid_aquatic:tiger_shark",
            "hybrid_aquatic:goblin_shark",
            "hybrid_aquatic:frilled_shark",
            "hybrid_aquatic:box_jellyfish",
            "hybrid_aquatic:moray_eel",
            "hybrid_aquatic:barracuda",
            "hybrid_aquatic:piranha",
            "hybrid_aquatic:viperfish",
            "hybrid_aquatic:anglerfish",
            "hybrid_aquatic:dragonfish",
            "hybrid_aquatic:colossal_squid",
            "hybrid_aquatic:giant_squid"
    );

    private static volatile Map<String, Integer> cachedOverrides = null;

    public static void invalidateOverrideCache() {
        cachedOverrides = null;
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        cachedOverrides = ProgressionSyncHandler.parseOverrides();
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        cachedOverrides = null;
        StructureTierRegistry.clearCache();
    }

    private static boolean isBlockedTier0SpawnType(MobSpawnType spawnType) {
        return spawnType == MobSpawnType.NATURAL
                || spawnType == MobSpawnType.CHUNK_GENERATION
                || spawnType == MobSpawnType.PATROL
                || spawnType == MobSpawnType.REINFORCEMENT
                || spawnType == MobSpawnType.EVENT
                || spawnType == MobSpawnType.JOCKEY;
    }

    private static boolean isTier0BlockedHostile(Mob mob) {
        if (mob instanceof Enemy) return true;
        if (mob.getType().getCategory() == MobCategory.MONSTER) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return TIER_0_BLOCKED_PREDATORS.contains(id.toString());
    }

    private int resolveEffectiveTier(ServerLevel serverLevel, BlockPos pos) {
        ResourceLocation dimId = serverLevel.dimension().location();
        Holder<Biome> biomeHolder = serverLevel.getBiome(pos);
        ResourceLocation biomeId = biomeHolder.unwrapKey().map(k -> k.location()).orElse(null);
        Map<String, Integer> overrides = cachedOverrides;
        if (overrides == null) {
            overrides = ProgressionSyncHandler.parseOverrides();
            cachedOverrides = overrides;
        }
        int biomeTier = Math.max(0, Math.min(5, BiomeTierResolver.resolveTier(dimId, biomeHolder, biomeId, overrides).level));
        int structureTier = StructureTierRegistry.getHighestStructureTierAt(serverLevel, pos);
        return Math.max(biomeTier, Math.min(5, structureTier));
    }

    /**
     * Fast-path natural spawn gate: keeps Tier 0 Homestead biomes completely free of natural/chunk-gen/patrol
     * hostile mobs and aggressive sharks while still allowing mobs inside Tier 1+ dungeons/structures,
     * mob spawners, spawn eggs, commands, and deliberate boss summons.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onMobPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (!isBlockedTier0SpawnType(event.getSpawnType())) return;
        Mob mob = event.getEntity();
        if (!isTier0BlockedHostile(mob)) return;
        ServerLevel serverLevel = event.getLevel().getLevel();
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (resolveEffectiveTier(serverLevel, pos) <= 0) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (!isBlockedTier0SpawnType(event.getSpawnType())) return;
        Mob mob = event.getEntity();
        if (!isTier0BlockedHostile(mob)) return;
        ServerLevel serverLevel = event.getLevel().getLevel();
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (resolveEffectiveTier(serverLevel, pos) <= 0) {
            event.setSpawnCancelled(true);
        }
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (!(mob instanceof Enemy)) return;

        CompoundTag pd = mob.getPersistentData();
        if (pd.contains(NBT_BIOME_TIER)) return;
        if (isCuratedBoss(mob)) return;
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;

        ResourceLocation dimId = serverLevel.dimension().location();
        Holder<Biome> biomeHolder = serverLevel.getBiome(mob.blockPosition());
        ResourceLocation biomeId = biomeHolder.unwrapKey().map(k -> k.location()).orElse(null);

        Map<String, Integer> overrides = cachedOverrides;
        if (overrides == null) {
            overrides = ProgressionSyncHandler.parseOverrides();
            cachedOverrides = overrides;
        }

        int biomeTier = Math.max(0, Math.min(5, BiomeTierResolver.resolveTier(dimId, biomeHolder, biomeId, overrides).level));
        int structureTier = StructureTierRegistry.getHighestStructureTierAt(serverLevel, mob.blockPosition());
        int tier = Math.max(biomeTier, Math.min(5, structureTier));

        pd.putInt(NBT_BIOME_TIER, tier);
        if (structureTier > biomeTier) {
            pd.putBoolean(NBT_STRUCTURE_SCALED, true);
        }

        if (tier < 1) return;

        boolean healthScaled = applyPermanentModifier(
                mob,
                Attributes.MAX_HEALTH,
                MOD_HEALTH_ID,
                HEALTH_MULT[tier],
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        );
        if (DAMAGE_MULT[tier] > 0.0) {
            applyPermanentModifier(
                    mob,
                    Attributes.ATTACK_DAMAGE,
                    MOD_DAMAGE_ID,
                    DAMAGE_MULT[tier],
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE
            );
        }
        if (ARMOR_ADD[tier] > 0.0) {
            applyPermanentModifier(
                    mob,
                    Attributes.ARMOR,
                    MOD_ARMOR_ID,
                    ARMOR_ADD[tier],
                    AttributeModifier.Operation.ADD_VALUE
            );
        }
        if (KB_RES_ADD[tier] > 0.0) {
            applyPermanentModifier(
                    mob,
                    Attributes.KNOCKBACK_RESISTANCE,
                    MOD_KB_RES_ID,
                    KB_RES_ADD[tier],
                    AttributeModifier.Operation.ADD_VALUE
            );
        }
        if (SPEED_MULT[tier] > 0.0) {
            applyPermanentModifier(
                    mob,
                    Attributes.MOVEMENT_SPEED,
                    MOD_SPEED_ID,
                    SPEED_MULT[tier],
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE
            );
        }

        if (healthScaled) {
            mob.setHealth(mob.getMaxHealth());
        }
    }

    private static boolean isCuratedBoss(Mob mob) {
        if (mob.getAttributeBaseValue(Attributes.MAX_HEALTH) >= 80.0 || mob.getMaxHealth() >= 80.0f) return true;
        if (CoopBossLootHandler.isBoss(mob)) return true;
        if (mob.getType().is(C_BOSSES) || mob.getType().is(FORGE_BOSSES)) return true;
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (BOSS_NAMESPACES.contains(typeId.getNamespace())) return true;
        return CURATED_BOSS_IDS.contains(typeId.toString());
    }

    private static boolean applyPermanentModifier(
            Mob mob,
            Holder<Attribute> attribute,
            ResourceLocation id,
            double amount,
            AttributeModifier.Operation operation
    ) {
        AttributeInstance inst = mob.getAttribute(attribute);
        if (inst == null || inst.hasModifier(id)) {
            return false;
        }
        inst.addPermanentModifier(new AttributeModifier(id, amount, operation));
        return true;
    }
}
