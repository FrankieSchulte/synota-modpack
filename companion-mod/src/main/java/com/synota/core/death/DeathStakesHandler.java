package com.synota.core.death;

import com.synota.core.config.SynotaConfig;
import com.synota.core.network.ShowToastPacket;
import com.synota.core.network.SynotaNetwork;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Selective Death Stakes designed to harmonize with PlayerRevive and Corpse:
 * - Only triggers on true death (after PlayerRevive bleedout expires or player gives up).
 * - Protects Soulbound core gear (#synota:soulbound, synota_soulbound NBT, or Soulbound enchants) across death.
 * - Puts a configurable % of unbanked physical carried coins at risk (scattering them physically at the death site
 *   with a small Frontier Recovery Toll, while ATM/Bank savings remain 100% protected!).
 */
public final class DeathStakesHandler {
    public static final TagKey<Item> SOULBOUND_TAG = ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "soulbound"));

    private static final Set<String> BUILTIN_SOULBOUND_IDS = Set.of(
            "synota:guild_charter",
            "synota:convergence_catalyst",
            "synota:guild_initiation_seal",
            "synota:frontier_boss_trophy"
    );

    private static final Map<String, Long> COIN_COPPER_VALUES = Map.of(
            "lightmanscurrency:coin_copper", 1L,
            "lightmanscurrency:coin_iron", 100L,
            "lightmanscurrency:coin_gold", 10_000L,
            "lightmanscurrency:coin_emerald", 1_000_000L,
            "lightmanscurrency:coin_diamond", 100_000_000L,
            "lightmanscurrency:coin_netherite", 10_000_000_000L
    );

    private record RespawnReport(int soulboundCount, long scatteredCopperValue, long tolledCopperValue) {}

    private final Map<UUID, List<ItemStack>> savedSoulbound = new ConcurrentHashMap<>();
    private final Map<UUID, RespawnReport> pendingReports = new ConcurrentHashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPlayerDrops(LivingDropsEvent event) {
        if (!SynotaConfig.SERVER.enableSelectiveDeathStakes.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;

        ServerLevel level = player.serverLevel();
        boolean protectSoulbound = SynotaConfig.SERVER.protectSoulboundItems.get();
        int lossPct = SynotaConfig.SERVER.unbankedCoinLossPercent.get();
        int feePct = SynotaConfig.SERVER.guildRecoveryFeePercent.get();
        boolean scatterPhysically = SynotaConfig.SERVER.dropLostCoinsPhysically.get();

        List<ItemStack> keptStacks = new ArrayList<>();
        List<ItemStack> toScatter = new ArrayList<>();
        long scatteredValue = 0L;
        long tolledValue = 0L;

        Iterator<ItemEntity> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemEntity dropEntity = it.next();
            ItemStack stack = dropEntity.getItem();
            if (stack.isEmpty()) continue;

            // 1. Soulbound preservation (removed before Corpse sweeps drops)
            if (protectSoulbound && isSoulbound(stack)) {
                keptStacks.add(stack.copy());
                it.remove();
                continue;
            }

            // 2. Unbanked carried coins risk
            if (lossPct > 0) {
                ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
                if (itemId != null) {
                    Long unitCopper = COIN_COPPER_VALUES.get(itemId.toString());
                    if (unitCopper != null) {
                        int count = stack.getCount();
                        int risked = Math.max(1, (int) Math.round(count * (lossPct / 100.0)));
                        risked = Math.min(count, risked);
                        int tolled = feePct > 0 ? Math.min(risked, (int) Math.round(risked * (feePct / 100.0))) : 0;
                        int scattered = risked - tolled;

                        stack.shrink(risked);
                        if (stack.isEmpty()) {
                            it.remove();
                        }

                        tolledValue += tolled * unitCopper;
                        if (scattered > 0 && scatterPhysically) {
                            ItemStack scatteredStack = new ItemStack(stack.getItem(), scattered);
                            toScatter.add(scatteredStack);
                            scatteredValue += scattered * unitCopper;
                        } else if (scattered > 0) {
                            tolledValue += scattered * unitCopper;
                        }
                    }
                }
            }
        }

        // Spawn glittering physical coins around death point (outside Corpse's sweep!)
        if (!toScatter.isEmpty()) {
            double px = player.getX();
            double py = player.getY() + 0.35;
            double pz = player.getZ();
            for (int i = 0; i < toScatter.size(); i++) {
                ItemStack coinStack = toScatter.get(i);
                double angle = (Math.PI * 2.0 * i) / Math.max(1, toScatter.size()) + level.random.nextDouble() * 0.4;
                double speed = 0.14 + level.random.nextDouble() * 0.08;
                ItemEntity coinEntity = new ItemEntity(level, px, py, pz, coinStack);
                coinEntity.setDeltaMovement(Math.cos(angle) * speed, 0.24, Math.sin(angle) * speed);
                coinEntity.setDefaultPickUpDelay();
                level.addFreshEntity(coinEntity);
            }
        }

        if (!keptStacks.isEmpty()) {
            savedSoulbound.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).addAll(keptStacks);
        }

        if (SynotaConfig.SERVER.sendRespawnStakesReport.get()
                && (!keptStacks.isEmpty() || scatteredValue > 0 || tolledValue > 0)) {
            pendingReports.put(player.getUUID(), new RespawnReport(keptStacks.size(), scatteredValue, tolledValue));
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        List<ItemStack> kept = savedSoulbound.remove(player.getUUID());
        if (kept != null) {
            for (ItemStack stack : kept) {
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
            }
        }

        RespawnReport report = pendingReports.remove(player.getUUID());
        if (report != null) {
            StringBuilder sub = new StringBuilder();
            if (report.scatteredCopperValue() > 0) {
                sub.append(formatTerrariaCoins(report.scatteredCopperValue())).append(" scattered");
            }
            if (report.tolledCopperValue() > 0) {
                if (!sub.isEmpty()) sub.append(" · ");
                sub.append(formatTerrariaCoins(report.tolledCopperValue())).append(" Guild toll");
            }
            if (report.soulboundCount() > 0) {
                if (!sub.isEmpty()) sub.append(" · ");
                sub.append(report.soulboundCount()).append(" soulbound kept");
            }
            if (sub.isEmpty()) {
                sub.append("Banked wealth remained safe.");
            }
            SynotaNetwork.sendToPlayer(player, new ShowToastPacket(
                    ShowToastPacket.Kind.DEATH_STAKES,
                    "Frontier Death Stakes",
                    sub.toString()
            ));
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        savedSoulbound.clear();
        pendingReports.clear();
    }

    private static boolean isSoulbound(ItemStack stack) {
        if (stack.is(SOULBOUND_TAG)) return true;
        if (stack.hasTag() && stack.getTag().getBoolean("synota_soulbound")) return true;

        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id != null && BUILTIN_SOULBOUND_IDS.contains(id.toString())) {
            return true;
        }

        Map<Enchantment, Integer> enchants = EnchantmentHelper.getEnchantments(stack);
        for (Enchantment ench : enchants.keySet()) {
            ResourceLocation enchId = ForgeRegistries.ENCHANTMENTS.getKey(ench);
            if (enchId != null && enchId.getPath().toLowerCase().contains("soulbound")) {
                return true;
            }
        }
        return false;
    }

    public static String formatTerrariaCoins(long totalCopper) {
        if (totalCopper <= 0) return "0c";
        long platinum = totalCopper / 1_000_000L;
        long rem = totalCopper % 1_000_000L;
        long gold = rem / 10_000L;
        rem %= 10_000L;
        long silver = rem / 100L;
        long copper = rem % 100L;

        StringBuilder sb = new StringBuilder();
        if (platinum > 0) sb.append(platinum).append("p ");
        if (gold > 0) sb.append(gold).append("g ");
        if (silver > 0) sb.append(silver).append("s ");
        if (copper > 0 || sb.isEmpty()) sb.append(copper).append("c");
        return sb.toString().trim();
    }
}
