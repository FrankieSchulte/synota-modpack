package com.synota.oracle.admin;

import com.synota.oracle.SynotaOracle;
import com.synota.oracle.config.OracleConfig;
import com.synota.oracle.prompt.VerityReplyParser;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Server-side execution engine for authorized Verity Admin world actions:
 * <ul>
 *   <li>{@code [action:strike:...]} — Calls down an Orbital Railgun strike at coordinates, player, or look point.</li>
 *   <li>{@code [action:spawn:...]} — Spawns 1–200 mobs/entities safely scattered so they never die to entity cramming.</li>
 *   <li>{@code [action:cmd:...]} — Executes safe Minecraft 1.21.1 / modded server commands with OP level 2 permissions.</li>
 * </ul>
 *
 * <p><strong>Hard Security Gate:</strong> Strictly verifies {@link VerityAdminManager#isVerityAdmin(ServerPlayer)}
 * on every invocation and blocks server-lifecycle / privilege-escalation commands even inside nested
 * {@code execute ... run ...} chains.
 */
public final class VerityAdminExecutor {
    public static final int DEFAULT_MAX_ACTIONS_PER_TURN = 10;
    public static final int DEFAULT_MAX_SPAWN_COUNT = 200;
    private static final int MAX_COMMAND_LENGTH = 512;
    private static final double FAR_LOOK_DISTANCE = 128.0;

    /** Server-lifecycle, security, and privilege-escalation commands permanently blocked from AI execution. */
    private static final Set<String> BLOCKED_ROOT_COMMANDS = Set.of(
            "stop",
            "restart",
            "op",
            "deop",
            "ban",
            "ban-ip",
            "banlist",
            "pardon",
            "pardon-ip",
            "kick",
            "whitelist",
            "save-off",
            "save-all",
            "save-on",
            "reload",
            "perf",
            "jfr",
            "debug",
            "publish",
            "setidletimeout",
            "transfer",
            "datapack",
            "forceload",
            "function"
    );

    /** Verity/Oracle administrative subcommands blocked to prevent AI self-escalation or config tampering. */
    private static final Set<String> BLOCKED_ORACLE_SUBCOMMANDS = Set.of(
            "admin",
            "setkey",
            "clearkey",
            "setttskey",
            "clearttskey",
            "seturl",
            "setttsurl",
            "setmodel",
            "setvoice",
            "setttsmodel",
            "voice",
            "personality"
    );

    private VerityAdminExecutor() {}

    public record ActionReceipt(boolean success, String label, String detail) {}

    public record CommandValidation(boolean allowed, String normalizedCommand, String rejectReason) {
        public static CommandValidation ok(String normalized) {
            return new CommandValidation(true, normalized, "");
        }

        public static CommandValidation blocked(String reason) {
            return new CommandValidation(false, "", reason);
        }
    }

    public record ResolvedLocation(ServerLevel level, BlockPos pos) {}

    /**
     * Executes any {@code ADMIN_*} actions produced by Verity for an explicitly authorized Verity Admin.
     * Non-admin players (including ungranted OPs) are silently rejected and execute zero actions.
     */
    public static List<ActionReceipt> executeAdminActions(
            ServerPlayer player,
            List<VerityReplyParser.CompanionAction> actions
    ) {
        if (player == null || actions == null || actions.isEmpty()) {
            return List.of();
        }
        List<VerityReplyParser.CompanionAction> adminActions = new ArrayList<>();
        for (VerityReplyParser.CompanionAction act : actions) {
            if (act.type().isAdminOnly()) {
                adminActions.add(act);
            }
        }
        if (adminActions.isEmpty()) {
            return List.of();
        }

        // HARD SERVER-SIDE SECURITY GATE: strictly require explicit /verity admin grant
        if (!VerityAdminManager.isVerityAdmin(player)) {
            SynotaOracle.LOGGER.warn(
                    "[Verity Admin] Blocked {} unexpected admin action(s) for non-Verity-Admin player {}.",
                    adminActions.size(),
                    player.getGameProfile().getName()
            );
            return List.of();
        }

        int maxActions = getMaxActionsPerTurn();
        List<ActionReceipt> receipts = new ArrayList<>();
        int executed = 0;

        for (VerityReplyParser.CompanionAction act : adminActions) {
            if (executed >= maxActions) {
                receipts.add(new ActionReceipt(
                        false,
                        "action limit",
                        "Skipped remaining action(s) — cap is " + maxActions + " per Verity reply."
                ));
                break;
            }
            executed++;
            switch (act.type()) {
                case ADMIN_STRIKE -> receipts.add(executeStrikeAction(player, act.value()));
                case ADMIN_SPAWN -> receipts.add(executeSpawnAction(player, act.value()));
                case ADMIN_CMD -> receipts.add(executeCommandAction(player, act.value()));
                default -> {}
            }
        }
        return List.copyOf(receipts);
    }

    /**
     * Public helper for {@code /oracle strike} and {@code [action:strike:...]}.
     */
    public static ActionReceipt executeStrikeAction(ServerPlayer player, String rawSpec) {
        ResolvedLocation target = resolveLocationSpec(player, rawSpec);
        if (target == null) {
            return new ActionReceipt(false, "strike " + safePreview(rawSpec), "Could not resolve target coordinates or player.");
        }
        VerityOrbitalStrikeBridge.StrikeResult res = VerityOrbitalStrikeBridge.triggerStrike(target.level(), target.pos());
        SynotaOracle.LOGGER.info(
                "[Verity Admin] {} triggered orbital strike at ({}, {}, {}) in {} (orbitalMod={}, notified={})",
                player.getGameProfile().getName(),
                target.pos().getX(),
                target.pos().getY(),
                target.pos().getZ(),
                target.level().dimension().location(),
                res.usedOrbitalRailgunMod(),
                res.notifiedPlayers()
        );
        return new ActionReceipt(res.success(), "Orbital Strike", res.detail());
    }

    /**
     * Public helper for {@code /oracle swarm} and {@code [action:spawn:...]}.
     */
    public static ActionReceipt executeSpawnAction(ServerPlayer player, String rawSpec) {
        if (rawSpec == null || rawSpec.isBlank()) {
            return new ActionReceipt(false, "spawn", "Missing entity and target specification.");
        }
        String cleaned = rawSpec.replace(',', ' ').trim();
        String[] tokens = cleaned.split("\\s+");
        if (tokens.length < 2) {
            return new ActionReceipt(false, "spawn " + safePreview(rawSpec), "Expected '<entity> <count> [location] [spread]'.");
        }

        String rawEntity = tokens[0].trim();
        int requestedCount;
        int locStartIdx;
        try {
            requestedCount = Integer.parseInt(tokens[1]);
            locStartIdx = 2;
        } catch (NumberFormatException nfe) {
            // Forgive omitted count (default 1) if second token looks like location
            requestedCount = 1;
            locStartIdx = 1;
        }

        int maxSpawn = getMaxSpawnCount();
        int count = Math.max(1, Math.min(maxSpawn, requestedCount));
        boolean capped = requestedCount > maxSpawn;

        // Parse optional trailing spread=<n> or numeric spread token
        List<String> locTokens = new ArrayList<>();
        Double explicitSpread = null;
        for (int i = locStartIdx; i < tokens.length; i++) {
            String tok = tokens[i];
            if (tok.toLowerCase(Locale.ROOT).startsWith("spread=")) {
                try {
                    explicitSpread = Double.parseDouble(tok.substring("spread=".length()));
                    continue;
                } catch (NumberFormatException ignored) {}
            }
            locTokens.add(tok);
        }

        // If 4+ tokens remain after entity & count and the last is a plain number (e.g. "120 64 -200 10" or "ShyLove 8")
        if (explicitSpread == null && locTokens.size() == 4 && isNumber(locTokens.get(3))) {
            explicitSpread = Double.parseDouble(locTokens.remove(3));
        } else if (explicitSpread == null && locTokens.size() == 2 && !isCoordToken(locTokens.get(0)) && isNumber(locTokens.get(1))) {
            explicitSpread = Double.parseDouble(locTokens.remove(1));
        }

        String locSpec = locTokens.isEmpty() ? "here" : String.join(" ", locTokens);
        ResolvedLocation target = resolveLocationSpec(player, locSpec);
        if (target == null) {
            return new ActionReceipt(false, "spawn " + rawEntity, "Could not resolve spawn location '" + locSpec + "'.");
        }

        return spawnSwarm(player, target.level(), target.pos(), rawEntity, count, explicitSpread, capped);
    }

    public static ActionReceipt spawnSwarm(
            ServerPlayer actor,
            ServerLevel level,
            BlockPos center,
            String rawEntity,
            int count,
            Double explicitSpread,
            boolean wasCapped
    ) {
        String low = rawEntity.toLowerCase(Locale.ROOT).trim();
        boolean poweredCreeper = false;
        boolean babyMob = false;
        String resolvedId = low;

        switch (low) {
            case "charged_creeper", "powered_creeper", "super_creeper", "minecraft:charged_creeper" -> {
                resolvedId = "minecraft:creeper";
                poweredCreeper = true;
            }
            case "baby_zombie", "minecraft:baby_zombie" -> {
                resolvedId = "minecraft:zombie";
                babyMob = true;
            }
            case "lightning", "lightning_bolt" -> resolvedId = "minecraft:lightning_bolt";
            case "tnt", "primed_tnt" -> resolvedId = "minecraft:tnt";
            case "dragon", "ender_dragon" -> resolvedId = "minecraft:ender_dragon";
            case "wither_boss" -> resolvedId = "minecraft:wither";
            default -> {
                if (!resolvedId.contains(":")) {
                    resolvedId = "minecraft:" + resolvedId;
                }
            }
        }

        if (resolvedId.equals("minecraft:player") || resolvedId.equals("synota_oracle:verity")) {
            return new ActionReceipt(false, "spawn " + resolvedId, "Cannot swarm-spawn '" + resolvedId + "'.");
        }

        ResourceLocation rl = ResourceLocation.tryParse(resolvedId);
        if (rl == null) {
            return new ActionReceipt(false, "spawn " + rawEntity, "Invalid entity ID '" + rawEntity + "'.");
        }
        Optional<EntityType<?>> optType = BuiltInRegistries.ENTITY_TYPE.getOptional(rl);
        if (optType.isEmpty()) {
            return new ActionReceipt(false, "spawn " + resolvedId, "Unknown entity type '" + resolvedId + "'.");
        }

        EntityType<?> entityType = optType.get();
        double spread;
        if (explicitSpread != null) {
            spread = Mth.clamp(explicitSpread, 0.0, 32.0);
        } else if (count <= 1) {
            spread = 0.0;
        } else if (count <= 10) {
            spread = 3.0;
        } else if (count <= 40) {
            spread = 6.0;
        } else if (count <= 100) {
            spread = 10.0;
        } else {
            spread = 14.0;
        }

        level.getChunkAt(center);
        RandomSource rng = level.random;
        int spawned = 0;

        for (int i = 0; i < count; i++) {
            double dx = 0.0;
            double dz = 0.0;
            if (spread > 0.05) {
                double radius = spread * Math.sqrt(rng.nextDouble());
                double angle = rng.nextDouble() * Math.PI * 2.0;
                dx = Math.cos(angle) * radius;
                dz = Math.sin(angle) * radius;
            }

            double sx = center.getX() + 0.5 + dx;
            double sz = center.getZ() + 0.5 + dz;
            double sy = findSafeSpawnY(level, Mth.floor(sx), center.getY(), Mth.floor(sz));

            Entity entity = entityType.create(level);
            if (entity == null) {
                break;
            }
            entity.moveTo(sx, sy, sz, rng.nextFloat() * 360.0f, 0.0f);

            if (entity instanceof Mob mob) {
                EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(BlockPos.containing(sx, sy, sz)), MobSpawnType.COMMAND, null);
            }
            if (poweredCreeper) {
                CompoundTag nbt = new CompoundTag();
                entity.saveWithoutId(nbt);
                nbt.putBoolean("powered", true);
                entity.load(nbt);
            }
            if (babyMob) {
                if (entity instanceof Zombie z) {
                    z.setBaby(true);
                } else if (entity instanceof AgeableMob ageable) {
                    ageable.setBaby(true);
                }
            }

            if (level.addFreshEntity(entity)) {
                spawned++;
            }
        }

        String entityLabel = poweredCreeper ? "charged creeper" : (babyMob ? "baby zombie" : resolvedId);
        String capSuffix = wasCapped ? " (capped at " + getMaxSpawnCount() + ")" : "";
        String spreadNote = spread > 0.05 ? String.format(Locale.ROOT, ", spread %.0fm", spread) : "";
        String detail = "Spawned " + spawned + "x " + entityLabel + " at ("
                + center.getX() + ", " + center.getY() + ", " + center.getZ() + ")" + spreadNote + capSuffix;

        SynotaOracle.LOGGER.info(
                "[Verity Admin] {} spawned {}x {} at ({}, {}, {}) in {}",
                actor.getGameProfile().getName(),
                spawned,
                entityLabel,
                center.getX(),
                center.getY(),
                center.getZ(),
                level.dimension().location()
        );
        return new ActionReceipt(spawned > 0, "Spawn " + entityLabel, detail);
    }

    public static ActionReceipt executeCommandAction(ServerPlayer player, String rawCmd) {
        CommandValidation check = validateCommand(rawCmd);
        if (!check.allowed()) {
            SynotaOracle.LOGGER.warn(
                    "[Verity Admin] Blocked command from {}: '{}' ({})",
                    player.getGameProfile().getName(),
                    safePreview(rawCmd),
                    check.rejectReason()
            );
            return new ActionReceipt(false, "/" + safePreview(rawCmd), check.rejectReason());
        }

        String cmd = check.normalizedCommand();
        MinecraftServer server = player.getServer();
        if (server == null) {
            return new ActionReceipt(false, "/" + cmd, "Server unavailable.");
        }

        CapturingCommandSource capture = new CapturingCommandSource();
        AtomicBoolean succeeded = new AtomicBoolean(true);

        CommandSourceStack adminSrc = player.createCommandSourceStack()
                .withSource(capture)
                .withPermission(2)
                .withCallback((ok, result) -> succeeded.set(ok));

        try {
            server.getCommands().performPrefixedCommand(adminSrc, cmd);
        } catch (Throwable t) {
            SynotaOracle.LOGGER.warn("[Verity Admin] Command '/{}' threw exception for {}: {}", cmd, player.getGameProfile().getName(), t.toString());
            return new ActionReceipt(false, "/" + cmd, t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName());
        }

        boolean ok = succeeded.get();
        String feedback = capture.lastMessage();
        SynotaOracle.LOGGER.info(
                "[Verity Admin] {} executed '/{}' -> ok={} ({})",
                player.getGameProfile().getName(),
                cmd,
                ok,
                feedback.isBlank() ? "done" : feedback
        );
        return new ActionReceipt(ok, "/" + cmd, feedback.isBlank() ? (ok ? "Executed" : "Command failed") : feedback);
    }

    /**
     * Validates a candidate Minecraft command against the server-safety denylist, inspecting both
     * the root command and any nested {@code execute ... run <subcommand>} chains.
     */
    public static CommandValidation validateCommand(String rawCommand) {
        if (rawCommand == null) {
            return CommandValidation.blocked("Empty command.");
        }
        String cmd = rawCommand.trim();
        while (cmd.startsWith("/")) {
            cmd = cmd.substring(1).trim();
        }
        if (cmd.isEmpty()) {
            return CommandValidation.blocked("Empty command.");
        }
        if (cmd.length() > MAX_COMMAND_LENGTH) {
            return CommandValidation.blocked("Command exceeds max length (" + MAX_COMMAND_LENGTH + " chars).");
        }
        for (int i = 0; i < cmd.length(); i++) {
            char ch = cmd.charAt(i);
            if (ch == '\n' || ch == '\r' || ch < 0x20) {
                return CommandValidation.blocked("Control characters are not allowed in commands.");
            }
        }

        List<String> tokens = tokenizeCommand(cmd);
        if (tokens.isEmpty()) {
            return CommandValidation.blocked("Empty command.");
        }

        int idx = 0;
        while (idx < tokens.size()) {
            String root = stripNamespace(tokens.get(idx)).toLowerCase(Locale.ROOT);
            if (BLOCKED_ROOT_COMMANDS.contains(root)) {
                return CommandValidation.blocked("Blocked '" + root + "' for server safety.");
            }
            if ((root.equals("verity") || root.equals("oracle")) && idx + 1 < tokens.size()) {
                String sub = tokens.get(idx + 1).toLowerCase(Locale.ROOT);
                if (BLOCKED_ORACLE_SUBCOMMANDS.contains(sub)) {
                    return CommandValidation.blocked("Blocked '/" + root + " " + sub + "' for security.");
                }
            }

            if (root.equals("execute")) {
                // Advance to the next 'run' keyword outside quoted strings and validate the nested command too
                int runIdx = -1;
                for (int j = idx + 1; j < tokens.size(); j++) {
                    if (tokens.get(j).equalsIgnoreCase("run")) {
                        runIdx = j;
                        break;
                    }
                }
                if (runIdx >= 0 && runIdx + 1 < tokens.size()) {
                    idx = runIdx + 1;
                    continue;
                }
            }
            break;
        }

        return CommandValidation.ok(cmd);
    }

    /**
     * Performs a far raycast (up to 128 blocks) from the admin's eyes so phrases like
     * "orbital strike right where I'm looking" work across distant hills or structures.
     */
    public static BlockPos raycastFarLookBlock(ServerPlayer player) {
        if (player == null) {
            return null;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(FAR_LOOK_DISTANCE));
        BlockHitResult hit = player.serverLevel().clip(new ClipContext(
                eye,
                end,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        ));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getBlockPos();
        }
        return null;
    }

    /**
     * Resolves flexible location strings: {@code here}, {@code looking}, {@code <playerName>},
     * {@code <x> <y> <z>}, {@code <x> auto <z>}, or {@code <x> <z>} (with optional {@code ~} relative coords).
     */
    public static ResolvedLocation resolveLocationSpec(ServerPlayer player, String rawSpec) {
        ServerLevel baseLevel = player.serverLevel();
        BlockPos basePos = player.blockPosition();
        if (rawSpec == null || rawSpec.isBlank()) {
            return new ResolvedLocation(baseLevel, basePos);
        }

        String trimmed = rawSpec.replace(',', ' ').trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);

        if (lower.equals("here") || lower.equals("me") || lower.equals("self") || lower.equals("@s")) {
            return new ResolvedLocation(baseLevel, basePos);
        }
        if (lower.equals("looking") || lower.equals("look") || lower.equals("target") || lower.equals("crosshair")) {
            BlockPos lookPos = raycastFarLookBlock(player);
            return new ResolvedLocation(baseLevel, lookPos != null ? lookPos : basePos);
        }

        String[] parts = trimmed.split("\\s+");

        // Check if entire spec matches an online player (including fuzzy space-stripped match for STT)
        ServerPlayer targetPlayer = findOnlinePlayerFlexible(player.getServer(), trimmed);
        if (targetPlayer != null) {
            return new ResolvedLocation(targetPlayer.serverLevel(), targetPlayer.blockPosition());
        }

        // Check <x> <y> <z> (with optional 'auto'/'surface' Y)
        if (parts.length >= 3 && isCoordToken(parts[0]) && isCoordToken(parts[2])) {
            Integer x = parseCoord(parts[0], basePos.getX());
            Integer z = parseCoord(parts[2], basePos.getZ());
            if (x != null && z != null) {
                Integer y;
                if (parts[1].equalsIgnoreCase("auto") || parts[1].equalsIgnoreCase("surface") || parts[1].equalsIgnoreCase("ground")) {
                    baseLevel.getChunkAt(new BlockPos(x, basePos.getY(), z));
                    y = baseLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                } else {
                    y = parseCoord(parts[1], basePos.getY());
                }
                if (y != null) {
                    y = Mth.clamp(y, baseLevel.getMinBuildHeight() + 1, baseLevel.getMaxBuildHeight() - 2);
                    return new ResolvedLocation(baseLevel, new BlockPos(x, y, z));
                }
            }
        }

        // Check <x> <z> (2 coordinates -> auto surface Y)
        if (parts.length == 2 && isCoordToken(parts[0]) && isCoordToken(parts[1])) {
            Integer x = parseCoord(parts[0], basePos.getX());
            Integer z = parseCoord(parts[1], basePos.getZ());
            if (x != null && z != null) {
                baseLevel.getChunkAt(new BlockPos(x, basePos.getY(), z));
                int y = baseLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                y = Mth.clamp(y, baseLevel.getMinBuildHeight() + 1, baseLevel.getMaxBuildHeight() - 2);
                return new ResolvedLocation(baseLevel, new BlockPos(x, y, z));
            }
        }

        // Single-token online player fallback (e.g. if trailing text existed)
        ServerPlayer firstTokPlayer = findOnlinePlayerFlexible(player.getServer(), parts[0]);
        if (firstTokPlayer != null) {
            return new ResolvedLocation(firstTokPlayer.serverLevel(), firstTokPlayer.blockPosition());
        }

        return null;
    }

    private static ServerPlayer findOnlinePlayerFlexible(MinecraftServer server, String candidate) {
        if (server == null || candidate == null || candidate.isBlank()) {
            return null;
        }
        String norm = candidate.trim().replaceAll("\\s+", "");
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            String name = sp.getGameProfile().getName();
            if (name.equalsIgnoreCase(candidate.trim()) || name.equalsIgnoreCase(norm)) {
                return sp;
            }
        }
        return null;
    }

    private static double findSafeSpawnY(ServerLevel level, int x, int baseY, int z) {
        int minY = level.getMinBuildHeight() + 1;
        int maxY = level.getMaxBuildHeight() - 3;
        int clampedBase = Mth.clamp(baseY, minY, maxY);

        // Scan near baseY for a 2-block-tall passable space standing on a solid block
        for (int dy = 0; dy <= 6; dy++) {
            for (int sign : (dy == 0 ? new int[]{1} : new int[]{1, -1})) {
                int y = Mth.clamp(clampedBase + dy * sign, minY, maxY);
                BlockPos feet = new BlockPos(x, y, z);
                BlockPos head = feet.above();
                BlockPos below = feet.below();
                if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                        && level.getBlockState(head).getCollisionShape(level, head).isEmpty()
                        && !level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                    return y;
                }
            }
        }
        // Fallback: open air at baseY if clear, otherwise surface height
        BlockPos baseFeet = new BlockPos(x, clampedBase, z);
        if (level.getBlockState(baseFeet).getCollisionShape(level, baseFeet).isEmpty()) {
            return clampedBase;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return Mth.clamp(surface, minY, maxY);
    }

    private static List<String> tokenizeCommand(String cmd) {
        List<String> tokens = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        char quote = 0;
        boolean escaped = false;
        int bracketDepth = 0;
        int braceDepth = 0;

        for (int i = 0; i < cmd.length(); i++) {
            char ch = cmd.charAt(i);
            if (quote != 0) {
                cur.append(ch);
                if (escaped) {
                    escaped = false;
                } else if (ch == '\\') {
                    escaped = true;
                } else if (ch == quote) {
                    quote = 0;
                }
            } else {
                if (ch == '"' || ch == '\'') {
                    quote = ch;
                    cur.append(ch);
                } else if (ch == '[') {
                    bracketDepth++;
                    cur.append(ch);
                } else if (ch == ']') {
                    if (bracketDepth > 0) bracketDepth--;
                    cur.append(ch);
                } else if (ch == '{') {
                    braceDepth++;
                    cur.append(ch);
                } else if (ch == '}') {
                    if (braceDepth > 0) braceDepth--;
                    cur.append(ch);
                } else if (Character.isWhitespace(ch) && bracketDepth == 0 && braceDepth == 0) {
                    if (!cur.isEmpty()) {
                        tokens.add(cur.toString());
                        cur.setLength(0);
                    }
                } else {
                    cur.append(ch);
                }
            }
        }
        if (!cur.isEmpty()) {
            tokens.add(cur.toString());
        }
        return tokens;
    }

    private static String stripNamespace(String token) {
        int colon = token.indexOf(':');
        return (colon >= 0 && colon + 1 < token.length()) ? token.substring(colon + 1) : token;
    }

    private static boolean isCoordToken(String tok) {
        if (tok == null || tok.isEmpty()) return false;
        if (tok.startsWith("~")) {
            return tok.length() == 1 || isNumber(tok.substring(1));
        }
        return isNumber(tok);
    }

    private static boolean isNumber(String tok) {
        try {
            Double.parseDouble(tok);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static Integer parseCoord(String tok, int base) {
        try {
            if (tok.startsWith("~")) {
                double offset = tok.length() == 1 ? 0.0 : Double.parseDouble(tok.substring(1));
                return Mth.floor(base + offset);
            }
            return Mth.floor(Double.parseDouble(tok));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int getMaxActionsPerTurn() {
        try {
            return OracleConfig.SERVER.adminMaxActionsPerTurn.get();
        } catch (Throwable ignored) {
            return DEFAULT_MAX_ACTIONS_PER_TURN;
        }
    }

    private static int getMaxSpawnCount() {
        try {
            return OracleConfig.SERVER.adminMaxSpawnCount.get();
        } catch (Throwable ignored) {
            return DEFAULT_MAX_SPAWN_COUNT;
        }
    }

    private static String safePreview(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        return s.length() > 80 ? s.substring(0, 80) + "..." : s;
    }

    private static final class CapturingCommandSource implements CommandSource {
        private String lastMsg = "";

        @Override
        public void sendSystemMessage(Component component) {
            if (component != null) {
                String text = component.getString().trim();
                if (!text.isEmpty()) {
                    lastMsg = text;
                }
            }
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }

        String lastMessage() {
            return lastMsg;
        }
    }
}
