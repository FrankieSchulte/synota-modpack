package com.synota.oracle.context;

import com.synota.oracle.admin.VerityAdminExecutor;
import com.synota.oracle.admin.VerityAdminManager;
import com.synota.oracle.admin.VerityOrbitalStrikeBridge;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.context.WorldContextSnapshot.AdminContext;
import com.synota.oracle.context.WorldContextSnapshot.CompanionContext;
import com.synota.oracle.context.WorldContextSnapshot.DiagnosticFinding;
import com.synota.oracle.context.WorldContextSnapshot.NearbyEntitySummary;
import com.synota.oracle.context.WorldContextSnapshot.NearbyScanContext;
import com.synota.oracle.context.WorldContextSnapshot.NotableBlockPos;
import com.synota.oracle.context.WorldContextSnapshot.OnlinePlayerLocation;
import com.synota.oracle.context.WorldContextSnapshot.PlayerContext;
import com.synota.oracle.context.WorldContextSnapshot.StatusEffectSummary;
import com.synota.oracle.context.WorldContextSnapshot.TargetBlockContext;
import com.synota.oracle.context.WorldContextSnapshot.TargetEntityContext;
import com.synota.oracle.entity.VerityCompanionManager;
import com.synota.oracle.entity.VerityEntity;
import com.synota.oracle.memory.VerityPlayerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Captures a complete, immutable {@link WorldContextSnapshot} strictly on the server thread:
 * player state (progression, armor, Curios, status effects, hotbar/key items), looked-at entity/boss
 * or block/BlockEntity (with sided capability probing), nearby living entities, compact 3D neighborhood
 * scan, live RecipeManager lookups, and deterministic diagnostics.
 *
 * <p>Enforces non-X-ray protection: disguised locked ores above the player's Party Tier are
 * reported as their disguise stone/deepslate/netherrack/holystone/end_stone block rather than leaking hidden veins.
 */
public final class WorldContextCollector {
    private static final int MAX_COUNT_ENTRIES = 18;
    private static final int MAX_NOTABLE_BLOCKS = 24;
    private static final int MAX_NEARBY_ENTITIES = 10;

    private static final Set<String> BACKGROUND_TERRAIN_IDS = Set.of(
            "minecraft:air",
            "minecraft:cave_air",
            "minecraft:void_air",
            "minecraft:stone",
            "minecraft:deepslate",
            "minecraft:dirt",
            "minecraft:grass_block",
            "minecraft:coarse_dirt",
            "minecraft:podzol",
            "minecraft:sand",
            "minecraft:red_sand",
            "minecraft:gravel",
            "minecraft:granite",
            "minecraft:diorite",
            "minecraft:andesite",
            "minecraft:tuff",
            "minecraft:netherrack",
            "minecraft:end_stone",
            "minecraft:bedrock",
            "minecraft:water",
            "minecraft:snow",
            "minecraft:short_grass",
            "minecraft:grass",
            "minecraft:tall_grass",
            "minecraft:oak_leaves",
            "minecraft:birch_leaves",
            "minecraft:spruce_leaves",
            "minecraft:dark_oak_leaves",
            "minecraft:jungle_leaves",
            "minecraft:acacia_leaves",
            Sm64ReflectionBridge.TERRAIN_PROXY_BLOCK,
            Sm64ReflectionBridge.WATER_PROXY_BLOCK
    );

    private static final Set<String> KNOWN_BOSS_ENTITY_IDS = Set.of(
            "minecraft:ender_dragon",
            "minecraft:wither",
            "minecraft:elder_guardian",
            "minecraft:warden",
            "mowziesmobs:ferrous_wroughtnaut",
            "mowziesmobs:frostmaw",
            "mowziesmobs:umvuthi",
            "mowziesmobs:sculptor",
            "bosses_of_mass_destruction:void_blossom",
            "bosses_of_mass_destruction:lich",
            "bosses_of_mass_destruction:gauntlet",
            "bosses_of_mass_destruction:obsidilith",
            "aether:sun_spirit",
            "aether:slider",
            "aether:valkyrie_queen",
            "deep_aether:eots_controller",
            "deep_aether:eots_segment",
            "eternal_starlight:the_gatekeeper",
            "eternal_starlight:starlight_golem",
            "eternal_starlight:lunar_monstrosity",
            "eternal_starlight:permafrost",
            "eternal_starlight:solar_creeper",
            "cataclysm:netherite_monstrosity",
            "cataclysm:ignis",
            "cataclysm:ender_guardian",
            "cataclysm:the_harbinger",
            "cataclysm:the_leviathan",
            "cataclysm:ancient_remnant",
            "cataclysm:maledictus",
            "cataclysm:scylla",
            "cataclysm:the_prowler",
            "block_factorys_bosses:yeti",
            "block_factorys_bosses:sandworm",
            "block_factorys_bosses:kraken",
            "block_factorys_bosses:infernal_dragon",
            "block_factorys_bosses:underworld_knight",
            "hybrid_aquatic:karkinos",
            "irons_spellbooks:dead_king",
            "irons_spellbooks:fire_boss",
            "born_in_chaos_v1:lord_pumpkinhead"
    );

    private WorldContextCollector() {}

    public static WorldContextSnapshot capture(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos playerPos = player.blockPosition();
        StageInspector.StageProfile stages = StageInspector.inspect(player);

        String dimension = level.dimension().location().toString();
        boolean inMushroomKingdom = Sm64ReflectionBridge.isMushroomKingdom(dimension);
        WorldContextSnapshot.MushroomKingdomContext sm64Ctx = inMushroomKingdom
                ? Sm64ReflectionBridge.inspect(level, player)
                : null;
        String biome = level.getBiome(playerPos)
                .unwrapKey()
                .map(k -> k.location().toString())
                .orElse("unknown");

        int maxNbtChars = OracleConfig.SERVER.maxNbtChars.get();
        HolderLookup.Provider registries = level.registryAccess();
        ItemStack mainhandStack = player.getMainHandItem();
        ItemStack offhandStack = player.getOffhandItem();
        NbtSanitizer.ItemInspection mainhand = NbtSanitizer.inspectItem(mainhandStack, registries, maxNbtChars);
        NbtSanitizer.ItemInspection offhand = NbtSanitizer.inspectItem(offhandStack, registries, maxNbtChars);

        Map<String, NbtSanitizer.ItemInspection> armor = collectEquippedArmor(player, registries, maxNbtChars);
        List<CuriosInspector.EquippedCurio> curios = CuriosInspector.inspect(player);
        List<StatusEffectSummary> activeEffects = collectStatusEffects(player);
        List<String> hotbarAndKeyItems = collectHotbarAndKeyItems(player);

        FtbQuestsInspector.QuestProgressSummary nextQuests = inMushroomKingdom
                ? null
                : FtbQuestsInspector.inspectNextQuests(player, stages.partyTier());

        PlayerContext playerCtx = new PlayerContext(
                player.getGameProfile().getName(),
                player.gameMode.getGameModeForPlayer().getName(),
                dimension,
                biome,
                playerPos.getX(),
                playerPos.getY(),
                playerPos.getZ(),
                player.getHealth(),
                player.getMaxHealth(),
                player.getFoodData().getFoodLevel(),
                stages,
                nextQuests,
                mainhand,
                offhand,
                armor,
                curios,
                activeEffects,
                hotbarAndKeyItems
        );

        // 1. Block raycast
        double blockReach = OracleConfig.SERVER.raycastDistance.get();
        double entityReach = OracleConfig.SERVER.entityRaycastDistance.get();
        Vec3 eyePos = player.getEyePosition();
        Vec3 lookVec = player.getLookAngle();
        Vec3 blockEndPos = eyePos.add(lookVec.scale(blockReach));

        BlockHitResult blockHit = level.clip(new ClipContext(
                eyePos,
                blockEndPos,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        ));
        if (blockHit.getType() != HitResult.Type.BLOCK) {
            blockHit = level.clip(new ClipContext(
                    eyePos,
                    blockEndPos,
                    ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.SOURCE_ONLY,
                    player
            ));
        }

        double blockDistSq = (blockHit.getType() == HitResult.Type.BLOCK)
                ? eyePos.distanceToSqr(blockHit.getLocation())
                : Double.MAX_VALUE;

        // 2. Entity raycast (wins primary focus when closer than hit block, or looking past block reach at a boss/mob)
        TargetEntityContext targetEntityCtx = null;
        if (OracleConfig.SERVER.includeNearbyEntities.get()) {
            double maxEntityDist = Math.min(entityReach, blockHit.getType() == HitResult.Type.BLOCK
                    ? Math.sqrt(blockDistSq) + 0.5
                    : entityReach);
            Vec3 entityEndPos = eyePos.add(lookVec.scale(maxEntityDist));
            AABB searchBox = player.getBoundingBox().expandTowards(lookVec.scale(maxEntityDist)).inflate(1.0);
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    player,
                    eyePos,
                    entityEndPos,
                    searchBox,
                    e -> e != player && !e.isSpectator() && e.isAlive(),
                    maxEntityDist * maxEntityDist
            );
            if (entityHit != null && entityHit.getEntity() != null) {
                double entityDistSq = eyePos.distanceToSqr(entityHit.getLocation());
                if (entityDistSq <= blockDistSq) {
                    targetEntityCtx = inspectTargetEntity(entityHit.getEntity(), Math.sqrt(entityDistSq), inMushroomKingdom);
                }
            }
        }

        // 3. Looked-at block inspection (skip occluding distant wall if aiming directly at an entity in front of it;
        //    inside Mushroom Kingdom, strip sm64_terrain_proxy & sm64_water_proxy and only surface genuine SM64 landmarks!)
        TargetBlockContext targetCtx = null;
        BlockPos targetPos = null;
        BlockState targetState = null;
        String targetBlockId = null;
        boolean targetIsMaskedOre = false;
        NbtSanitizer.BlockEntityInspection targetBe = null;
        Item targetBlockItem = null;

        if (targetEntityCtx == null && blockHit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = blockHit.getBlockPos();
            BlockState hitState = level.getBlockState(hitPos);
            Direction hitFace = blockHit.getDirection();
            String rawId = blockIdOf(hitState);

            if (inMushroomKingdom) {
                String landmarkName = Sm64ReflectionBridge.friendlyLandmarkName(rawId, hitState);
                if (landmarkName != null) {
                    targetPos = hitPos;
                    targetState = hitState;
                    targetBlockId = rawId;
                    double distance = eyePos.distanceTo(Vec3.atCenterOf(hitPos));
                    targetCtx = new TargetBlockContext(
                            rawId,
                            landmarkName,
                            hitPos.getX(),
                            hitPos.getY(),
                            hitPos.getZ(),
                            distance,
                            "",
                            Map.of(),
                            null
                    );
                }
            } else {
                targetPos = hitPos;
                targetState = hitState;

                // Non-X-ray masking for disguised locked ores above the player's current Party Tier
                String maskedId = maskLockedOreIfNeeded(targetState, rawId, stages.partyTier());
                boolean isMaskedOre = !maskedId.equals(rawId);
                targetIsMaskedOre = isMaskedOre;
                targetBlockId = maskedId;

                double distance = eyePos.distanceTo(Vec3.atCenterOf(targetPos));
                Map<String, String> props = isMaskedOre ? Map.of() : extractBlockStateProperties(targetState);
                String displayName = isMaskedOre
                        ? friendlyDisguiseName(maskedId)
                        : targetState.getBlock().getName().getString();

                if (!isMaskedOre) {
                    Item asItem = targetState.getBlock().asItem();
                    if (asItem != Items.AIR) {
                        targetBlockItem = asItem;
                    }
                    if (OracleConfig.SERVER.includeBlockEntityNbt.get()) {
                        BlockEntity be = level.getBlockEntity(targetPos);
                        if (be != null) {
                            targetBe = NbtSanitizer.inspectBlockEntity(be, hitFace, maxNbtChars);
                        }
                    }
                }

                targetCtx = new TargetBlockContext(
                        targetBlockId,
                        displayName,
                        targetPos.getX(),
                        targetPos.getY(),
                        targetPos.getZ(),
                        distance,
                        hitFace != null ? hitFace.getName() : "",
                        props,
                        targetBe
                );
            }
        }

        // 4. Nearby notable entities (in Mushroom Kingdom, include non-living Power Stars, Coins & Launch Cannons!)
        List<NearbyEntitySummary> nearbyEntities = List.of();
        if (OracleConfig.SERVER.includeNearbyEntities.get()) {
            nearbyEntities = inMushroomKingdom
                    ? scanNearbySm64Entities(level, player, Math.max(entityReach, 28.0))
                    : scanNearbyEntities(level, player, entityReach);
        }

        // 5. Compact 3D scan around target block (or player feet)
        NearbyScanContext nearbyScan = null;
        if (OracleConfig.SERVER.includeNearbyScan.get()) {
            BlockPos scanCenter = targetPos != null ? targetPos : playerPos;
            nearbyScan = inMushroomKingdom
                    ? scanSm64Landmarks(level, scanCenter, 12, 6)
                    : scanNeighborhood(
                            level,
                            scanCenter,
                            OracleConfig.SERVER.scanHorizontalRadius.get(),
                            OracleConfig.SERVER.scanVerticalRadius.get(),
                            stages.partyTier()
                    );
        }

        // 6. Live RecipeManager lookup (omitted inside Mushroom Kingdom for pure immersion)
        List<RecipeLookupHelper.LiveRecipeSummary> liveRecipes = List.of();
        if (!inMushroomKingdom && OracleConfig.SERVER.includeLiveRecipes.get()) {
            liveRecipes = RecipeLookupHelper.lookupRelevantRecipes(level, mainhandStack, targetBlockItem);
        }

        // 7. Companion presence, Karma/Affinity & persistent memory
        VerityCompanionManager.CompanionPresence presence = VerityCompanionManager.inspectPresence(player);
        VerityPlayerData.ProfileSnapshot profile = VerityPlayerData.snapshot(player);
        CompanionContext companionCtx = new CompanionContext(
                presence.location(),
                presence.mode(),
                presence.distanceBlocks(),
                presence.muffledInBag(),
                profile.recentlyPunched(),
                profile.karma(),
                profile.affinityBand(),
                OracleConfig.resolvePersonalityMode(),
                profile.facts()
        );

        // 8. Live held-item / target lock diagnosis & deterministic pre-checks (omitted inside Mushroom Kingdom)
        WorldContextSnapshot.ItemLockDiagnosis heldItemLock = inMushroomKingdom
                ? null
                : DiagnosticEngine.diagnoseHeldItemLock(player, stages, mainhandStack, offhandStack);
        WorldContextSnapshot.TargetLockDiagnosis targetLock = (inMushroomKingdom || targetPos == null || targetState == null)
                ? null
                : DiagnosticEngine.diagnoseTargetBlockLock(player, stages, targetState, targetBlockId, targetIsMaskedOre);

        List<DiagnosticFinding> diagnostics = inMushroomKingdom
                ? List.of()
                : DiagnosticEngine.runDiagnostics(
                        player,
                        level,
                        stages,
                        mainhandStack,
                        offhandStack,
                        mainhand,
                        offhand,
                        curios,
                        activeEffects,
                        hotbarAndKeyItems,
                        targetPos,
                        targetState,
                        targetBlockId,
                        targetIsMaskedOre,
                        targetBe
                );

        // 9. Explicit Verity Admin context (ONLY populated for players granted /verity admin <name>)
        AdminContext adminContext = VerityAdminManager.isVerityAdmin(player)
                ? collectAdminContext(player, level)
                : null;

        return new WorldContextSnapshot(
                playerCtx,
                companionCtx,
                sm64Ctx,
                targetEntityCtx,
                targetCtx,
                nearbyEntities,
                nearbyScan,
                liveRecipes,
                heldItemLock,
                targetLock,
                diagnostics,
                adminContext
        );
    }

    private static AdminContext collectAdminContext(ServerPlayer player, ServerLevel level) {
        BlockPos farLook = VerityAdminExecutor.raycastFarLookBlock(player);
        String farLookStr = farLook != null
                ? (farLook.getX() + ", " + farLook.getY() + ", " + farLook.getZ())
                : "";

        List<OnlinePlayerLocation> players = new ArrayList<>();
        if (player.getServer() != null) {
            for (ServerPlayer sp : player.getServer().getPlayerList().getPlayers()) {
                if (sp.hasDisconnected()) {
                    continue;
                }
                BlockPos pos = sp.blockPosition();
                players.add(new OnlinePlayerLocation(
                        sp.getGameProfile().getName(),
                        sp.serverLevel().dimension().location().toString(),
                        pos.getX(),
                        pos.getY(),
                        pos.getZ(),
                        sp.getHealth(),
                        sp.getMaxHealth()
                ));
            }
        }

        return new AdminContext(
                true,
                VerityOrbitalStrikeBridge.isOrbitalRailgunLoaded(),
                farLookStr,
                level.getDayTime() % 24000L,
                level.isRaining(),
                level.isThundering(),
                List.copyOf(players)
        );
    }

    private static Map<String, NbtSanitizer.ItemInspection> collectEquippedArmor(
            ServerPlayer player,
            HolderLookup.Provider registries,
            int maxNbtChars
    ) {
        Map<String, NbtSanitizer.ItemInspection> armor = new LinkedHashMap<>();
        addArmorSlot(armor, "head", player.getItemBySlot(EquipmentSlot.HEAD), registries, maxNbtChars);
        addArmorSlot(armor, "chest", player.getItemBySlot(EquipmentSlot.CHEST), registries, maxNbtChars);
        addArmorSlot(armor, "legs", player.getItemBySlot(EquipmentSlot.LEGS), registries, maxNbtChars);
        addArmorSlot(armor, "feet", player.getItemBySlot(EquipmentSlot.FEET), registries, maxNbtChars);
        return armor;
    }

    private static void addArmorSlot(
            Map<String, NbtSanitizer.ItemInspection> out,
            String slotKey,
            ItemStack stack,
            HolderLookup.Provider registries,
            int maxNbtChars
    ) {
        if (stack != null && !stack.isEmpty()) {
            NbtSanitizer.ItemInspection inspected = NbtSanitizer.inspectItem(stack, registries, Math.min(maxNbtChars, 320));
            if (inspected != null) {
                out.put(slotKey, inspected);
            }
        }
    }

    private static List<StatusEffectSummary> collectStatusEffects(LivingEntity entity) {
        List<StatusEffectSummary> out = new ArrayList<>();
        for (MobEffectInstance inst : entity.getActiveEffects()) {
            if (out.size() >= 12) {
                break;
            }
            String id = inst.getEffect().unwrapKey()
                    .map(k -> k.location().toString())
                    .orElse("unknown");
            out.add(new StatusEffectSummary(
                    id,
                    inst.getAmplifier() + 1,
                    inst.isInfiniteDuration() ? -1 : Math.max(0, inst.getDuration() / 20),
                    inst.isInfiniteDuration(),
                    inst.getEffect().value().isBeneficial()
            ));
        }
        return List.copyOf(out);
    }

    private static List<String> collectHotbarAndKeyItems(ServerPlayer player) {
        List<String> out = new ArrayList<>();
        var inv = player.getInventory();
        int totalSlots = inv.getContainerSize();

        // Compact hotbar (slots 0..8)
        for (int i = 0; i < Math.min(9, totalSlots); i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) {
                continue;
            }
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(st.getItem());
            String id = key != null ? key.toString() : "unknown";
            out.add("hotbar[" + i + "]:" + id + (st.getCount() > 1 ? " x" + st.getCount() : ""));
        }

        // Highlight key Synota progression items sitting anywhere in main inventory (slots 9..35)
        for (int i = 9; i < Math.min(36, totalSlots); i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) {
                continue;
            }
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(st.getItem());
            String id = key != null ? key.toString() : "";
            if (id.startsWith("synota:")
                    || id.contains("trophy")
                    || id.contains("spell_book")
                    || id.contains("wallet")
                    || id.equals("compactmachines:personal_shrinking_device")
                    || id.equals("functionalstorage:linking_tool")
                    || id.equals("functionalstorage:configuration_tool")
                    || id.equals("fluxnetworks:flux_configurator")
                    || id.equals("reliquary:alkahestry_tome")) {
                out.add("inv:" + id + (st.getCount() > 1 ? " x" + st.getCount() : ""));
                if (out.size() >= 16) {
                    break;
                }
            }
        }
        return List.copyOf(out);
    }

    private static TargetEntityContext inspectTargetEntity(Entity entity, double distance, boolean inMushroomKingdom) {
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String entityId = key != null ? key.toString() : "unknown";
        String rawName = entity.getDisplayName().getString();
        String displayName = (inMushroomKingdom || (Sm64ReflectionBridge.isImmersionEnabled() && Sm64ReflectionBridge.isSm64EntityId(entityId)))
                ? Sm64ReflectionBridge.friendlyEntityName(entityId, rawName)
                : rawName;
        BlockPos pos = entity.blockPosition();

        boolean living = false;
        float health = 0f;
        float maxHealth = 0f;
        int armorVal = 0;
        boolean bossLike = false;
        List<StatusEffectSummary> effects = List.of();
        String droppedItem = "";

        if (entity instanceof LivingEntity le) {
            living = true;
            health = le.getHealth();
            maxHealth = le.getMaxHealth();
            armorVal = le.getArmorValue();
            bossLike = isBossLike(entityId, le);
            effects = collectStatusEffects(le);
        } else if (entity instanceof ItemEntity ie) {
            ItemStack st = ie.getItem();
            if (!st.isEmpty()) {
                ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(st.getItem());
                String itemId = itemKey != null ? itemKey.toString() : "unknown";
                droppedItem = itemId + " x" + st.getCount() + " (" + st.getHoverName().getString() + ")";
            }
        }

        return new TargetEntityContext(
                entityId,
                displayName,
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                distance,
                living,
                health,
                maxHealth,
                armorVal,
                bossLike,
                effects,
                droppedItem
        );
    }

    private static List<NearbyEntitySummary> scanNearbyEntities(ServerLevel level, ServerPlayer player, double radius) {
        AABB box = player.getBoundingBox().inflate(radius);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                e -> e != player && !(e instanceof VerityEntity) && e.isAlive() && !e.isSpectator()
        );
        if (candidates.isEmpty()) {
            return List.of();
        }

        Vec3 playerPos = player.position();
        List<NearbyEntitySummary> summaries = new ArrayList<>(candidates.size());
        for (LivingEntity le : candidates) {
            ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(le.getType());
            String id = key != null ? key.toString() : "unknown";
            boolean boss = isBossLike(id, le);
            double dist = playerPos.distanceTo(le.position());
            summaries.add(new NearbyEntitySummary(
                    id,
                    le.getDisplayName().getString(),
                    le.getHealth(),
                    le.getMaxHealth(),
                    dist,
                    boss
            ));
        }

        // Prioritize bosses first, then closest living entities
        summaries.sort(Comparator
                .comparing(NearbyEntitySummary::bossLike).reversed()
                .thenComparingDouble(NearbyEntitySummary::distance));

        if (summaries.size() > MAX_NEARBY_ENTITIES) {
            return List.copyOf(summaries.subList(0, MAX_NEARBY_ENTITIES));
        }
        return List.copyOf(summaries);
    }

    /**
     * Scans ALL nearby Mushroom Kingdom entities (including non-living Power Stars, Toads, Pink Bob-omb Buddies,
     * Cap/Blue Coin Switches, Red/Blue/Yellow Coins, Launch Cannons, and Sky Coin Rings alongside King Bob-omb,
     * Chain Chomp, Koopa the Quick, Bob-ombs, and Goombas) with clean human names.
     */
    private static List<NearbyEntitySummary> scanNearbySm64Entities(ServerLevel level, ServerPlayer player, double radius) {
        AABB box = player.getBoundingBox().inflate(radius);
        List<Entity> candidates = level.getEntities(
                player,
                box,
                e -> e.isAlive() && !e.isSpectator() && !(e instanceof VerityEntity)
        );
        if (candidates.isEmpty()) {
            return List.of();
        }

        Vec3 playerPos = player.position();
        List<NearbyEntitySummary> notable = new ArrayList<>();
        int yellowCoinCount = 0;
        double closestYellowDist = Double.MAX_VALUE;
        int blueCoinCount = 0;
        double closestBlueDist = Double.MAX_VALUE;

        for (Entity e : candidates) {
            ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
            String id = key != null ? key.toString() : "unknown";
            if (!Sm64ReflectionBridge.isSm64EntityId(id) && !(e instanceof LivingEntity)) {
                continue;
            }
            double dist = playerPos.distanceTo(e.position());
            if (id.equals("mario64_dimension:yellow_coin") || id.equals("mario64_dimension:coin")) {
                yellowCoinCount++;
                if (dist < closestYellowDist) {
                    closestYellowDist = dist;
                }
                continue;
            }
            if (id.equals("mario64_dimension:blue_coin")) {
                blueCoinCount++;
                if (dist < closestBlueDist) {
                    closestBlueDist = dist;
                }
                continue;
            }

            String friendlyName = Sm64ReflectionBridge.friendlyEntityName(id, e.getDisplayName().getString());
            float hp = 0f;
            float maxHp = 0f;
            boolean boss = false;
            if (e instanceof LivingEntity le) {
                hp = le.getHealth();
                maxHp = le.getMaxHealth();
                boss = isBossLike(id, le);
            }
            notable.add(new NearbyEntitySummary(id, friendlyName, hp, maxHp, dist, boss));
        }

        notable.sort(Comparator
                .comparingInt((NearbyEntitySummary s) -> sm64EntityPriority(s.entityId()))
                .thenComparingDouble(NearbyEntitySummary::distance));

        List<NearbyEntitySummary> out = new ArrayList<>();
        int reservedCoinSlots = (yellowCoinCount > 0 ? 1 : 0) + (blueCoinCount > 0 ? 1 : 0);
        int maxSlots = MAX_NEARBY_ENTITIES - reservedCoinSlots;
        for (int i = 0; i < Math.min(notable.size(), maxSlots); i++) {
            out.add(notable.get(i));
        }
        if (blueCoinCount > 0) {
            String blueLabel = blueCoinCount == 1 ? "Blue Coin" : (blueCoinCount + " Blue Coins");
            out.add(new NearbyEntitySummary("mario64_dimension:blue_coin", blueLabel, 0f, 0f, closestBlueDist, false));
        }
        if (yellowCoinCount > 0) {
            String coinLabel = yellowCoinCount == 1 ? "Yellow Coin" : (yellowCoinCount + " Yellow Coins");
            out.add(new NearbyEntitySummary("mario64_dimension:yellow_coin", coinLabel, 0f, 0f, closestYellowDist, false));
        }
        return List.copyOf(out);
    }

    private static int sm64EntityPriority(String id) {
        return switch (id) {
            case "mario64_dimension:king_bob_omb" -> 0;
            case "mario64_dimension:chain_chomp", "mario64_dimension:koopa_quick" -> 1;
            case "mario64_dimension:power_star", "mario64_dimension:cap_switch" -> 2;
            case "mario64_dimension:toad",
                    "mario64_dimension:bobomb_buddy",
                    "mario64_dimension:blue_coin_switch",
                    "mario64_dimension:launch_cannon" -> 3;
            case "mario64_dimension:red_coin",
                    "mario64_dimension:koopa_flag",
                    "mario64_dimension:wooden_post",
                    "mario64_dimension:sky_coin_ring" -> 4;
            case "mario64_dimension:bob_omb",
                    "mario64_dimension:goomba",
                    "mario64_dimension:bowling_ball",
                    "mario64_dimension:water_bomb" -> 5;
            case "mario64_dimension:chain_chomp_gate",
                    "mario64_dimension:checkerboard_platform",
                    "mario64_dimension:seesaw_platform" -> 6;
            case "mario64_dimension:sm64_door", "mario64_dimension:blue_fish" -> 7;
            default -> 8;
        };
    }

    private static NearbyScanContext scanSm64Landmarks(ServerLevel level, BlockPos center, int rHoriz, int rVert) {
        Map<String, Boolean> seen = new LinkedHashMap<>();
        List<NotableBlockPos> landmarks = new ArrayList<>();
        for (int dy = -rVert; dy <= rVert; dy++) {
            for (int dx = -rHoriz; dx <= rHoriz; dx++) {
                for (int dz = -rHoriz; dz <= rHoriz; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir()) continue;
                    String id = blockIdOf(st);
                    String friendly = Sm64ReflectionBridge.friendlyLandmarkName(id, st);
                    if (friendly != null && !seen.containsKey(friendly)) {
                        seen.put(friendly, Boolean.TRUE);
                        landmarks.add(new NotableBlockPos(friendly, dx, dy, dz, ""));
                        if (landmarks.size() >= 8) {
                            return new NearbyScanContext(center.getX(), center.getY(), center.getZ(), rHoriz, rVert, Map.of(), List.copyOf(landmarks));
                        }
                    }
                }
            }
        }
        return new NearbyScanContext(center.getX(), center.getY(), center.getZ(), rHoriz, rVert, Map.of(), List.copyOf(landmarks));
    }

    private static boolean isBossLike(String entityId, LivingEntity entity) {
        if (KNOWN_BOSS_ENTITY_IDS.contains(entityId)) {
            return true;
        }
        String lower = entityId.toLowerCase(Locale.ROOT);
        if (lower.startsWith("block_factorys_bosses:")
                || lower.contains("boss")
                || lower.contains("guardian")
                || lower.contains("monstrosity")) {
            return true;
        }
        return entity.getMaxHealth() >= 100.0f && !entity.canChangeDimensions(entity.level(), entity.level());
    }

    private static NearbyScanContext scanNeighborhood(
            ServerLevel level,
            BlockPos center,
            int rHoriz,
            int rVert,
            int playerPartyTier
    ) {
        Map<String, Integer> rawCounts = new LinkedHashMap<>();
        List<NotableBlockPos> notable = new ArrayList<>();

        for (int dy = -rVert; dy <= rVert; dy++) {
            for (int dx = -rHoriz; dx <= rHoriz; dx++) {
                for (int dz = -rHoriz; dz <= rHoriz; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir()) {
                        continue;
                    }
                    String rawId = blockIdOf(st);
                    String id = maskLockedOreIfNeeded(st, rawId, playerPartyTier);
                    if (BACKGROUND_TERRAIN_IDS.contains(id)) {
                        continue;
                    }

                    rawCounts.merge(id, 1, Integer::sum);

                    if (notable.size() < MAX_NOTABLE_BLOCKS && isNotableStructureOrMachineBlock(id, level.getBlockEntity(p) != null)) {
                        String summary = compactStateHighlight(st);
                        notable.add(new NotableBlockPos(id, dx, dy, dz, summary));
                    }
                }
            }
        }

        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(rawCounts.entrySet());
        sorted.sort(Comparator.comparingInt((Map.Entry<String, Integer> e) -> e.getValue()).reversed());
        Map<String, Integer> topCounts = new LinkedHashMap<>();
        for (int i = 0; i < Math.min(sorted.size(), MAX_COUNT_ENTRIES); i++) {
            Map.Entry<String, Integer> entry = sorted.get(i);
            topCounts.put(entry.getKey(), entry.getValue());
        }

        return new NearbyScanContext(
                center.getX(),
                center.getY(),
                center.getZ(),
                rHoriz,
                rVert,
                topCounts,
                List.copyOf(notable)
        );
    }

    private static boolean isNotableStructureOrMachineBlock(String id, boolean hasBlockEntity) {
        if (hasBlockEntity) {
            return true;
        }
        return id.contains("controller")
                || id.contains("drain")
                || id.contains("tank")
                || id.contains("gauge")
                || id.contains("faucet")
                || id.contains("basin")
                || id.contains("table")
                || id.contains("melter")
                || id.contains("heater")
                || id.contains("portal")
                || id.contains("altar")
                || id.contains("plate")
                || id.contains("pedestal")
                || id.contains("pylon")
                || id.contains("spreader")
                || id.contains("pool")
                || id.contains("bowl")
                || id.contains("chalk_glyph")
                || id.contains("obelisk")
                || id.contains("forge")
                || id.contains("disk_drive")
                || id.contains("alloy_smelter")
                || id.contains("sag_mill")
                || id.contains("metallurgic_infuser")
                || id.contains("digital_miner")
                || id.contains("fission_reactor")
                || id.contains("fission_fuel")
                || id.contains("control_rod")
                || id.contains("turbine_")
                || id.contains("rotational_complex")
                || id.contains("electromagnetic_coil")
                || id.contains("pressure_disperser")
                || id.contains("sps_")
                || id.contains("supercharged_coil")
                || id.contains("fusion_reactor")
                || id.contains("reactor")
                || id.contains("energizing")
                || id.contains("thermo_generator")
                || id.contains("magmator")
                || id.contains("furnator")
                || id.contains("solar_panel")
                || id.contains("ender_cell")
                || id.contains("ender_gate")
                || id.contains("flux_")
                || id.contains("drawer")
                || id.contains("compact")
                || id.contains("shelf")
                || id.contains("enchanting_table")
                || id.contains("library")
                || id.contains("foundry")
                || id.contains("casting_")
                || id.contains("gun_bench")
                || id.contains("macerator")
                || id.contains("turret")
                || id.contains("jewelcrafting")
                || id.contains("keg")
                || id.contains("feeding_trough")
                || id.contains("rune")
                || id.contains("cauldron")
                || id.contains("soulforge")
                || id.contains("ritualstone")
                || id.contains("campfire")
                || id.contains("stove")
                || id.equals("minecraft:reinforced_deepslate")
                || id.contains("conduit")
                || id.contains("pipe")
                || id.contains("cable");
    }

    private static String compactStateHighlight(BlockState state) {
        StringBuilder sb = new StringBuilder();
        for (Property<?> prop : state.getProperties()) {
            String name = prop.getName();
            if (name.equals("in_structure")
                    || name.equals("facing")
                    || name.equals("active")
                    || name.equals("lit")
                    || name.equals("powered")) {
                if (!sb.isEmpty()) {
                    sb.append(',');
                }
                sb.append(name).append('=').append(state.getValue(prop));
            }
        }
        return sb.isEmpty() ? "" : "[" + sb + "]";
    }

    private static Map<String, String> extractBlockStateProperties(BlockState state) {
        Map<String, String> props = new LinkedHashMap<>();
        for (Property<?> prop : state.getProperties()) {
            props.put(prop.getName(), String.valueOf(state.getValue(prop)));
        }
        return props;
    }

    private static String maskLockedOreIfNeeded(BlockState state, String rawId, int playerPartyTier) {
        int requiredTier = DiagnosticEngine.getRequiredTierForOre(state, rawId);
        if (requiredTier <= 0 || playerPartyTier >= requiredTier) {
            return rawId;
        }
        if (rawId.startsWith("aether:")
                || rawId.startsWith("deep_aether:")
                || rawId.startsWith("aethersdelight:")) {
            return "aether:holystone";
        }
        if (rawId.contains("deepslate") || rawId.equals("malum:cthonic_gold_ore")) {
            return "minecraft:deepslate";
        }
        if (rawId.contains("end_") || rawId.contains("endstone") || rawId.equals("silentgear:azure_silver_ore")) {
            return "minecraft:end_stone";
        }
        if (rawId.equals("minecraft:ancient_debris")
                || rawId.equals("occultism:iesnium_ore")
                || rawId.equals("malum:blazing_quartz_ore")
                || rawId.equals("silentgear:crimson_iron_ore")
                || rawId.contains("nether")) {
            return "minecraft:netherrack";
        }
        return "minecraft:stone";
    }

    private static String friendlyDisguiseName(String maskedId) {
        return switch (maskedId) {
            case "aether:holystone" -> "Holystone";
            case "minecraft:deepslate" -> "Deepslate";
            case "minecraft:netherrack" -> "Netherrack";
            case "minecraft:end_stone" -> "End Stone";
            default -> "Stone";
        };
    }

    private static String blockIdOf(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key != null ? key.toString() : "unknown";
    }
}
