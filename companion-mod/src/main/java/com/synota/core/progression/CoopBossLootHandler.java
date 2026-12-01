package com.synota.core.progression;

import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Co-op Boss Loot Sharing & Boss Kill Fateweaver Reroll Token rewards:
 * 1. Tracks every ServerPlayer who damages a boss (directly, via projectile, or via owned summon/pet)
 *    within a 5-minute window, plus any alive teammate within 48 blocks when the boss falls.
 * 2. When enableCoopBossLootSharing is true, the killer receives the normal world drop while every
 *    additional participating teammate receives an independent personal roll of the boss's LootTable
 *    delivered straight to their inventory (or dropped at their feet targeting only them).
 * 3. Every participating player (solo and co-op) independently rolls for a Fateweaver Reroll Token
 *    (synota:perk_reroll_token) scaled by boss tier (T1: 25%, T2: 35%, T3: 50%, T4: 75%, T5: 100%).
 */
public final class CoopBossLootHandler {
    private static final long PARTICIPATION_WINDOW_TICKS = 6000L; // 5 minutes
    private static final double NEARBY_COOP_RADIUS_SQ = 48.0 * 48.0;
    private static final ResourceLocation REROLL_TOKEN_ID =
            ResourceLocation.fromNamespaceAndPath("synota", "perk_reroll_token");

    public static final TagKey<EntityType<?>> FORGE_BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("forge", "bosses"));

    public static final Set<String> BOSS_NAMESPACES = Set.of(
            "cataclysm",
            "bosses_of_mass_destruction",
            "block_factorys_bosses"
    );

    /** Non-final boss phases or boss-summoned appendages that should NOT trigger full boss loot/reroll rewards. */
    private static final Set<String> EXCLUDED_MINION_OR_PHASE_IDS = Set.of(
            "block_factorys_bosses:kraken_tentacle",
            "born_in_chaos_v1:lord_pumpkinhead",
            "born_in_chaos_v1:lord_pumpkinhead_withouta_horse",
            "born_in_chaos_v1:sir_pumpkinhead",
            "born_in_chaos_v1:sir_pumpkinhead_without_horse",
            "born_in_chaos_v1:supreme_bonescaller",
            "born_in_chaos_v1:lifestealer"
    );

    /** Canonical curated boss registry ID -> Frontier Tier (1..5). */
    public static final Map<String, Integer> CURATED_BOSS_TIERS = Map.ofEntries(
            // Tier 1 Bosses (25% Reroll Token)
            Map.entry("minecraft:elder_guardian", 1),
            Map.entry("mowziesmobs:ferrous_wroughtnaut", 1),
            Map.entry("mowziesmobs:frostmaw", 1),
            Map.entry("mowziesmobs:umvuthi", 1),
            Map.entry("mowziesmobs:sculptor", 1),
            Map.entry("bosses_of_mass_destruction:void_blossom", 1),
            Map.entry("born_in_chaos_v1:dire_hound_leader", 1),
            Map.entry("born_in_chaos_v1:missioner", 1),
            Map.entry("born_in_chaos_v1:nightmare_stalker", 1),
            Map.entry("terramity:duskrok", 1),
            Map.entry("terramity:gob", 1),

            // Tier 2 Bosses (35% Reroll Token)
            Map.entry("aether:slider", 2),
            Map.entry("aether:valkyrie_queen", 2),
            Map.entry("aether:sun_spirit", 2),
            Map.entry("deep_aether:eots_controller", 2),
            Map.entry("bosses_of_mass_destruction:lich", 2),
            Map.entry("irons_spellbooks:dead_king", 2),
            Map.entry("skarrier_mobs:slither_matriarch", 2),
            Map.entry("skarrier_mobs:colossadon", 2),
            Map.entry("skarrier_mobs:tunnel_gore", 2),
            Map.entry("skarrier_mobs:grave_construct", 2),
            Map.entry("skarrier_mobs:grave_construct_phase_melee", 2),
            Map.entry("skarrier_mobs:grave_construct_phase_ranged", 2),
            Map.entry("block_factorys_bosses:yeti", 2),
            Map.entry("block_factorys_bosses:sandworm", 2),
            Map.entry("born_in_chaos_v1:sir_the_headless", 2),
            Map.entry("born_in_chaos_v1:fallen_chaos_knight", 2),
            Map.entry("eternal_starlight:the_gatekeeper", 2),
            Map.entry("eternal_starlight:starlight_golem", 2),
            Map.entry("terramity:super_sniffer", 2),
            Map.entry("terramity:trial_guardian", 2),

            // Tier 3 Bosses (50% Reroll Token)
            Map.entry("minecraft:wither", 3),
            Map.entry("minecraft:warden", 3),
            Map.entry("bosses_of_mass_destruction:gauntlet", 3),
            Map.entry("deeperdarker:shriek_worm", 3),
            Map.entry("deeperdarker:stalker", 3),
            Map.entry("cataclysm:netherite_monstrosity", 3),
            Map.entry("cataclysm:ignis", 3),
            Map.entry("terramity:hellrok", 3),
            Map.entry("terramity:ultra_sniffer", 3),
            Map.entry("block_factorys_bosses:kraken", 3),
            Map.entry("block_factorys_bosses:underworld_knight", 3),
            Map.entry("block_factorys_bosses:infernal_dragon", 3),
            Map.entry("eternal_starlight:lunar_monstrosity", 3),
            Map.entry("eternal_starlight:permafrost", 3),
            Map.entry("born_in_chaos_v1:krampus", 3),
            Map.entry("born_in_chaos_v1:supreme_bonescaller_stage_2", 3),
            Map.entry("born_in_chaos_v1:lifestealer_true_form", 3),
            Map.entry("born_in_chaos_v1:lord_the_headless", 3),

            // Tier 4 Bosses (75% Reroll Token)
            Map.entry("minecraft:ender_dragon", 4),
            Map.entry("bosses_of_mass_destruction:obsidilith", 4),
            Map.entry("cataclysm:ender_guardian", 4),
            Map.entry("cataclysm:the_harbinger", 4),
            Map.entry("cataclysm:the_leviathan", 4),
            Map.entry("cataclysm:ancient_remnant", 4),
            Map.entry("cataclysm:maledictus", 4),
            Map.entry("cataclysm:scylla", 4),
            Map.entry("botania:doppleganger", 4),
            Map.entry("terramity:enchanter_merlin", 4),
            Map.entry("terramity:sorceress_circe", 4),
            Map.entry("eternal_starlight:solar_creeper", 4),
            Map.entry("skarrier_mobs:endorah_body", 4),
            Map.entry("skarrier_mobs:endorah_head_main", 4),
            Map.entry("skarrier_mobs:endorah_head_main_flying", 4),

            // Tier 5 Bosses (100% Guaranteed Reroll Token)
            Map.entry("terramity:gundalf", 5),
            Map.entry("terramity:virtue", 5)
    );

    // bossUUID -> (playerUUID -> lastHitGameTime)
    private final Map<UUID, Map<UUID, Long>> bossParticipants = new ConcurrentHashMap<>();

    public static boolean isBoss(Mob mob) {
        if (mob == null) return false;
        ResourceLocation typeId = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        if (typeId != null) {
            String fullId = typeId.toString();
            if (EXCLUDED_MINION_OR_PHASE_IDS.contains(fullId)) {
                return false;
            }
            if (CURATED_BOSS_TIERS.containsKey(fullId)) {
                return true;
            }
            if (BOSS_NAMESPACES.contains(typeId.getNamespace())) {
                return true;
            }
        }
        if (mob instanceof WitherBoss || mob instanceof EnderDragon
                || mob instanceof ElderGuardian || mob instanceof Warden) {
            return true;
        }
        if (mob.getType().is(FORGE_BOSSES)) {
            return true;
        }
        // Safe fallback for unmapped modded bosses: check BASE max health (never scaled regular mobs!)
        if (!mob.getPersistentData().contains(BiomeMobScalingHandler.NBT_BIOME_TIER)
                && mob instanceof Enemy
                && mob.getAttributeBaseValue(Attributes.MAX_HEALTH) >= 120.0) {
            return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0f) return;
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof Mob boss) || !isBoss(boss)) return;

        ServerPlayer attacker = resolvePlayerFromSource(event.getSource(), boss.getServer());
        if (attacker == null || attacker.isSpectator()) return;

        long now = boss.level().getGameTime();
        bossParticipants
                .computeIfAbsent(boss.getUUID(), k -> new ConcurrentHashMap<>())
                .put(attacker.getUUID(), now);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof Mob boss) || !isBoss(boss)) return;
        if (!(boss.level() instanceof ServerLevel level)) return;

        MinecraftServer server = level.getServer();
        long now = level.getGameTime();
        Map<UUID, Long> recorded = bossParticipants.remove(boss.getUUID());

        ServerPlayer killer = resolvePlayerFromSource(event.getSource(), server);
        LinkedHashSet<ServerPlayer> participants = new LinkedHashSet<>();

        if (killer != null && !killer.isSpectator() && killer.serverLevel() == level) {
            participants.add(killer);
        }
        if (recorded != null) {
            for (Map.Entry<UUID, Long> entry : recorded.entrySet()) {
                if (now - entry.getValue() > PARTICIPATION_WINDOW_TICKS) continue;
                ServerPlayer sp = server.getPlayerList().getPlayer(entry.getKey());
                if (sp != null && sp.isAlive() && !sp.isSpectator() && sp.serverLevel() == level) {
                    participants.add(sp);
                }
            }
        }
        for (ServerPlayer nearby : level.players()) {
            if (nearby.isAlive() && !nearby.isSpectator() && nearby.distanceToSqr(boss) <= NEARBY_COOP_RADIUS_SQ) {
                participants.add(nearby);
            }
        }

        if (participants.isEmpty()) return;

        String bossName = boss.getDisplayName().getString();

        // 1. Per-player Co-op Boss Loot Sharing (only for 2nd, 3rd, ... participants — zero solo duplication!)
        if (SynotaConfig.SERVER.enableCoopBossLootSharing.get() && participants.size() > 1) {
            ServerPlayer primaryRecipient = (killer != null && participants.contains(killer))
                    ? killer
                    : participants.iterator().next();
            ResourceLocation lootTableId = boss.getLootTable();
            LootTable table = server.getLootData().getLootTable(lootTableId);

            for (ServerPlayer participant : participants) {
                if (participant == primaryRecipient) continue;
                DamageSource participantSource = level.damageSources().playerAttack(participant);
                LootParams params = new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, boss.position())
                        .withParameter(LootContextParams.THIS_ENTITY, boss)
                        .withParameter(LootContextParams.DAMAGE_SOURCE, participantSource)
                        .withOptionalParameter(LootContextParams.KILLER_ENTITY, participant)
                        .withOptionalParameter(LootContextParams.DIRECT_KILLER_ENTITY, participant)
                        .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, participant)
                        .withLuck(participant.getLuck())
                        .create(LootContextParamSets.ENTITY);

                List<ItemStack> rolled = table.getRandomItems(params);
                int granted = 0;
                for (ItemStack stack : rolled) {
                    if (stack == null || stack.isEmpty()) continue;
                    giveOrDropPersonalItem(participant, stack.copy());
                    granted++;
                }
                if (granted > 0) {
                    participant.sendSystemMessage(Component.literal(
                            "§6✦ §bCo-op Boss Share: §fYou received your personal loot share from §e" + bossName + "§f!"
                    ));
                }
            }
        }

        // 2. Boss Kill Fateweaver Reroll Token Rewards (independent roll per participating player, solo & co-op!)
        Item rerollTokenItem = ForgeRegistries.ITEMS.getValue(REROLL_TOKEN_ID);
        if (rerollTokenItem != null && rerollTokenItem != Items.AIR) {
            int tier = resolveBossTier(boss, level);
            double chance = rerollChanceForTier(tier);
            for (ServerPlayer participant : participants) {
                if (chance >= 1.0 || participant.getRandom().nextDouble() < chance) {
                    giveOrDropPersonalItem(participant, new ItemStack(rerollTokenItem, 1));
                    participant.sendSystemMessage(Component.literal(
                            "§6★ Fateweaver's Favor: §e" + bossName + " §6granted you a §fFateweaver Reroll Token§6!"
                    ));
                    SynotaNetwork.sendToPlayer(participant, new ShowToastPacket(
                            ShowToastPacket.Kind.UNLOCK,
                            "Fateweaver's Favor",
                            bossName + " granted you a Fateweaver Reroll Token!"
                    ));
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || bossParticipants.isEmpty()) return;
        MinecraftServer server = event.getServer();
        if (server == null || server.getTickCount() % 600 != 0) return;

        long overworldNow = server.overworld().getGameTime();
        Iterator<Map.Entry<UUID, Map<UUID, Long>>> it = bossParticipants.entrySet().iterator();
        while (it.hasNext()) {
            Map<UUID, Long> players = it.next().getValue();
            players.entrySet().removeIf(e -> Math.abs(overworldNow - e.getValue()) > PARTICIPATION_WINDOW_TICKS);
            if (players.isEmpty()) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        bossParticipants.clear();
    }

    private static double rerollChanceForTier(int tier) {
        return switch (tier) {
            case 1 -> 0.25;
            case 2 -> 0.35;
            case 3 -> 0.50;
            case 4 -> 0.75;
            default -> 1.00;
        };
    }

    private static int resolveBossTier(Mob boss, ServerLevel level) {
        ResourceLocation typeId = ForgeRegistries.ENTITY_TYPES.getKey(boss.getType());
        if (typeId != null) {
            Integer mapped = CURATED_BOSS_TIERS.get(typeId.toString());
            if (mapped != null) {
                return Math.max(1, Math.min(5, mapped));
            }
        }
        ResourceLocation dimId = level.dimension().location();
        Holder<Biome> biomeHolder = level.getBiome(boss.blockPosition());
        ResourceLocation biomeId = biomeHolder.unwrapKey().map(k -> k.location()).orElse(null);
        int resolved = BiomeTierResolver.resolveTier(dimId, biomeId, ProgressionSyncHandler.parseOverrides()).level;
        return Math.max(1, Math.min(5, resolved));
    }

    private static ServerPlayer resolvePlayerFromSource(DamageSource source, MinecraftServer server) {
        if (source == null || server == null) return null;
        Entity entity = source.getEntity();
        if (entity instanceof ServerPlayer sp) return sp;

        Entity direct = source.getDirectEntity();
        if (direct instanceof ServerPlayer sp) return sp;
        if (direct instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer sp) return sp;

        if (entity != null) {
            CompoundTag pd = entity.getPersistentData();
            if (pd.hasUUID("synota_summon_owner")) {
                return server.getPlayerList().getPlayer(pd.getUUID("synota_summon_owner"));
            }
            if (entity instanceof OwnableEntity own && own.getOwnerUUID() != null) {
                return server.getPlayerList().getPlayer(own.getOwnerUUID());
            }
        }
        return null;
    }

    private static void giveOrDropPersonalItem(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (player.getInventory().add(stack)) {
            player.inventoryMenu.broadcastChanges();
            return;
        }
        if (!stack.isEmpty()) {
            ItemEntity dropped = new ItemEntity(player.level(), player.getX(), player.getY() + 0.2, player.getZ(), stack);
            dropped.setTarget(player.getUUID());
            dropped.setNoPickUpDelay();
            player.level().addFreshEntity(dropped);
        }
    }
}
