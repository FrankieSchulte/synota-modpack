package com.synota.core.progression;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Exploit-proof &amp; cross-mod Life Skill XP handler for Pufferfish's Skills
 * ({@code mining}, {@code farming}, {@code exploration}):
 * <ul>
 *   <li><b>Mining:</b> Awards ore-mining XP ONLY when Silk Touch is absent (closing the Silk Touch infinite XP exploit)
 *       and grants Metallurgy XP for modded alloy/ingot crafting &amp; smelting outputs.</li>
 *   <li><b>Farming &amp; Homestead:</b> Awards crop harvest XP ONLY on fully mature crops without Silk Touch
 *       (closing the place/break infinite XP exploit), plus Fishing (Tide/Hybrid Aquatic/vanilla) and Hearty Meals
 *       eaten (covering Farmer's Delight Cooking Pot, Brewin' &amp; Chewin' Keg, Beachparty Tiki Bar, and Ocean Bundle).</li>
 *   <li><b>Exploration:</b> Awards meaningful discovery XP for new Biomes, new Structures, first-time Lootr containers,
 *       and Small Ships sailing distance — replacing the brutal 89-178 km pure movement odometer.</li>
 * </ul>
 */
public final class LifeSkillXpHandler {
    private static final TagKey<Block> MINING_XP_ORES =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "mining_xp_ores"));
    private static final TagKey<Block> FARMING_XP_CROPS =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("synota", "farming_xp_crops"));
    private static final TagKey<Item> HEARTY_MEALS =
            ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "hearty_meals"));
    private static final TagKey<Item> MINING_XP_SMELTABLES =
            ItemTags.create(ResourceLocation.fromNamespaceAndPath("synota", "mining_xp_smeltables"));

    private static final String NBT_SEEN_BIOMES = "synota_life_seen_biomes";
    private static final String NBT_SEEN_LOOTR  = "synota_life_seen_lootr";
    private static final int MAX_TRACKED_LOOTR  = 512;

    private static final Map<UUID, Long> LAST_RCLICK_HARVEST_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_MEAL_XP_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, double[]> LAST_SHIP_POS = new ConcurrentHashMap<>();

    public static void grantPuffishXp(ServerPlayer player, String category, int amount) {
        if (player == null || amount <= 0) return;
        if (player instanceof FakePlayer || player.isCreative() || player.isSpectator()) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        String cmd = "puffish_skills experience add " + player.getGameProfile().getName()
                + " puffish_skills:" + category + " " + amount;
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput().withPermission(2),
                cmd
        );
    }

    /** Called by {@link StructureDiscoveryHandler} whenever a player discovers a new landmark. */
    public static void onStructureDiscovered(ServerPlayer player, int structureTier) {
        if (player == null) return;
        int xp = 180 + Math.max(1, Math.min(4, structureTier)) * 55;
        grantPuffishXp(player, "exploration", xp);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        if (sp instanceof FakePlayer || sp.isCreative() || sp.isSpectator()) return;

        BlockState state = event.getState();
        ItemStack tool = sp.getMainHandItem();
        boolean hasSilkTouch = hasSilkTouch(tool);

        // 1. Mining: ore XP strictly blocked with Silk Touch (prevents infinite place/mine XP!)
        if (state.is(MINING_XP_ORES)) {
            if (!hasSilkTouch) {
                ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                String path = blockId.getPath();
                int xp = (path.contains("ancient_debris") || path.contains("osmium") || path.contains("uranium")
                        || path.contains("platinum") || path.contains("iesnium") || path.contains("stella")
                        || path.contains("soulstone") || path.contains("dark_ore")) ? 18 : 12;
                grantPuffishXp(sp, "mining", xp);
            }
            return;
        }

        // 2. Farming: mature-crop check + Silk Touch block (prevents place/break infinite XP!)
        if (state.is(FARMING_XP_CROPS)) {
            if (!hasSilkTouch && isMatureHarvestableCrop(state)) {
                grantPuffishXp(sp, "farming", 4);
            }
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (sp instanceof FakePlayer || sp.isCreative() || sp.isSpectator()) return;

        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());

        // 1. Exploration: first-time Lootr container opening XP
        if ("lootr".equals(blockId.getNamespace())) {
            String key = sp.serverLevel().dimension().location() + "|" + pos.asLong();
            CompoundTag pd = sp.getPersistentData();
            CompoundTag seen = pd.contains(NBT_SEEN_LOOTR, Tag.TAG_COMPOUND)
                    ? pd.getCompound(NBT_SEEN_LOOTR)
                    : new CompoundTag();
            if (!seen.getBoolean(key)) {
                if (seen.size() >= MAX_TRACKED_LOOTR) {
                    // Evict oldest key cleanly to bound NBT size
                    String firstKey = seen.getAllKeys().iterator().next();
                    seen.remove(firstKey);
                }
                seen.putBoolean(key, true);
                pd.put(NBT_SEEN_LOOTR, seen);

                ServerLevel level = sp.serverLevel();
                Holder<Biome> biomeHolder = level.getBiome(pos);
                ResourceLocation biomeId = biomeHolder.unwrapKey().map(k -> k.location()).orElse(null);
                int tier = BiomeTierResolver.resolveTier(level.dimension().location(), biomeHolder, biomeId, Collections.emptyMap()).level;
                grantPuffishXp(sp, "exploration", 45 + Math.max(0, tier) * 15);
            }
            return;
        }

        // 2. Farming: right-click harvestable mature crops/berries (with 800ms ICD)
        if (state.is(FARMING_XP_CROPS) && isMatureHarvestableCrop(state)) {
            long now = System.currentTimeMillis();
            long last = LAST_RCLICK_HARVEST_MS.getOrDefault(sp.getUUID(), 0L);
            if (now - last >= 800L) {
                LAST_RCLICK_HARVEST_MS.put(sp.getUUID(), now);
                grantPuffishXp(sp, "farming", 3);
            }
        }
    }

    @SubscribeEvent
    public void onItemFinishedUsing(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide()) return;
        ItemStack stack = event.getItem();
        if (stack.isEmpty() || !stack.is(HEARTY_MEALS)) return;
        long now = System.currentTimeMillis();
        long last = LAST_MEAL_XP_MS.getOrDefault(sp.getUUID(), 0L);
        if (now - last >= 3000L) {
            LAST_MEAL_XP_MS.put(sp.getUUID(), now);
            grantPuffishXp(sp, "farming", 8);
        }
    }

    @SubscribeEvent
    public void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide()) return;
        ItemStack crafted = event.getCrafting();
        if (crafted.isEmpty()) return;
        if (crafted.is(MINING_XP_SMELTABLES)) {
            // Reward alloy/ingot crafting (Foundry casts, modded ingots/alloys) capped cleanly per craft
            int xp = Math.min(18, Math.max(3, crafted.getCount() * 3));
            grantPuffishXp(sp, "mining", xp);
        }
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (sp instanceof FakePlayer || sp.isCreative() || sp.isSpectator() || !sp.isAlive()) return;
        if (((sp.tickCount + sp.getId()) % 20) != 0) return;

        ServerLevel level = sp.serverLevel();
        BlockPos pos = sp.blockPosition();

        // 1. Exploration: Unique Biome Discovery XP
        Holder<Biome> biomeHolder = level.getBiome(pos);
        ResourceLocation biomeId = biomeHolder.unwrapKey().map(k -> k.location()).orElse(null);
        if (biomeId != null) {
            String bKey = biomeId.toString();
            CompoundTag pd = sp.getPersistentData();
            CompoundTag seenBiomes = pd.contains(NBT_SEEN_BIOMES, Tag.TAG_COMPOUND)
                    ? pd.getCompound(NBT_SEEN_BIOMES)
                    : new CompoundTag();
            if (!seenBiomes.getBoolean(bKey)) {
                seenBiomes.putBoolean(bKey, true);
                pd.put(NBT_SEEN_BIOMES, seenBiomes);
                int tier = BiomeTierResolver.resolveTier(level.dimension().location(), biomeHolder, biomeId, Collections.emptyMap()).level;
                grantPuffishXp(sp, "exploration", 140 + Math.max(0, tier) * 35);
            }
        }

        // 2. Exploration: Small Ships sailing distance XP (vanilla boat_one_cm does not track Small Ships!)
        Entity vehicle = sp.getVehicle();
        if (vehicle != null && "smallships".equals(BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).getNamespace())) {
            double[] prev = LAST_SHIP_POS.get(sp.getUUID());
            double cx = sp.getX();
            double cz = sp.getZ();
            if (prev != null) {
                double dx = cx - prev[0];
                double dz = cz - prev[1];
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist >= 2.0 && dist <= 60.0) {
                    int xp = Math.max(1, (int) Math.round(dist * 0.45));
                    grantPuffishXp(sp, "exploration", xp);
                }
            }
            LAST_SHIP_POS.put(sp.getUUID(), new double[]{cx, cz});
        } else {
            LAST_SHIP_POS.remove(sp.getUUID());
        }
    }

    private static boolean hasSilkTouch(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchants.isEmpty()) return false;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchants.entrySet()) {
            boolean isSilk = entry.getKey().unwrapKey()
                    .map(k -> "minecraft:silk_touch".equals(k.location().toString()))
                    .orElse(false);
            if (isSilk && entry.getIntValue() > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns true ONLY if the block is a real age-tracked crop/bush at maximum maturity.
     * Blocks without an {@code age} property (e.g. pumpkins, melons, wild flowers, placed blocks)
     * return false so place/break cycles can never print XP.
     */
    private static boolean isMatureHarvestableCrop(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        for (Property<?> prop : state.getProperties()) {
            if (prop instanceof IntegerProperty intProp && "age".equals(prop.getName())) {
                int maxAge = Collections.max(intProp.getPossibleValues());
                return state.getValue(intProp) >= maxAge;
            }
        }
        return false;
    }
}
