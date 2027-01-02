package com.noobplayz.automationwatchdog.command;

import com.noobplayz.automationwatchdog.alerts.AlertManager;
import com.noobplayz.automationwatchdog.core.MonitorRegistry;
import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.RegionScanner;
import com.noobplayz.automationwatchdog.core.WatchdogManager;
import com.noobplayz.automationwatchdog.core.WatchdogZone;
import com.noobplayz.automationwatchdog.data.ConfigManager;
import com.noobplayz.automationwatchdog.data.InventoryScanner;
import com.noobplayz.automationwatchdog.data.ProductionHistory;
import com.noobplayz.automationwatchdog.data.ZoneStore;
import com.noobplayz.automationwatchdog.monitors.Monitor;
import com.noobplayz.automationwatchdog.net.ZoneNetworkHandler;
import com.noobplayz.automationwatchdog.selection.SelectionData;
import com.noobplayz.automationwatchdog.selection.SelectionManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.inventory.Inventory;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class WatchdogCommand {
    private static final List<String> TYPES =
            List.of("farm", "storage", "production", "activity", "region");
    private static final int MAX_REGION_VOLUME = 25000;
    private static final long MAX_ZONE_VOLUME = 1_000_000L;

    private static final SuggestionProvider<ServerCommandSource> TYPE_SUGGESTIONS =
            (ctx, builder) -> {
                for (String t : TYPES) builder.suggest(t);
                return builder.buildFuture();
            };

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, reg, env) -> build(dispatcher));
    }

    private static void build(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("watchdog")
                .requires(src -> src.hasPermissionLevel(2))
                .then(CommandManager.literal("add")
                        .then(CommandManager.literal("region")
                                .executes(ctx -> addRegion(ctx, ""))
                                .then(CommandManager.argument("label", StringArgumentType.greedyString())
                                        .executes(ctx -> addRegion(ctx,
                                                StringArgumentType.getString(ctx, "label")))))
                        .then(CommandManager.argument("type", StringArgumentType.word())
                                .suggests(TYPE_SUGGESTIONS)
                                .then(CommandManager.argument("pos", BlockPosArgumentType.blockPos())
                                        .executes(ctx -> add(ctx, ""))
                                        .then(CommandManager.argument("label", StringArgumentType.greedyString())
                                                .executes(ctx -> add(ctx,
                                                        StringArgumentType.getString(ctx, "label")))))))
                .then(CommandManager.literal("remove")
                        .then(CommandManager.argument("type", StringArgumentType.word())
                                .suggests(TYPE_SUGGESTIONS)
                                .then(CommandManager.argument("pos", BlockPosArgumentType.blockPos())
                                        .executes(WatchdogCommand::remove))))
                .then(CommandManager.literal("filter")
                        .then(CommandManager.argument("type", StringArgumentType.word())
                                .suggests(TYPE_SUGGESTIONS)
                                .then(CommandManager.argument("pos", BlockPosArgumentType.blockPos())
                                        .executes(WatchdogCommand::showFilter)
                                        .then(CommandManager.argument("item", StringArgumentType.word())
                                                .executes(WatchdogCommand::setFilter)))))
                .then(CommandManager.literal("assign")
                        .then(CommandManager.argument("type", StringArgumentType.word())
                                .suggests(TYPE_SUGGESTIONS)
                                .then(CommandManager.argument("pos", BlockPosArgumentType.blockPos())
                                        .then(CommandManager.argument("item", StringArgumentType.word())
                                                .executes(WatchdogCommand::assign)))))
                .then(CommandManager.literal("inspect")
                        .then(CommandManager.argument("pos", BlockPosArgumentType.blockPos())
                                .executes(WatchdogCommand::inspect)))
                .then(CommandManager.literal("scan")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .executes(ctx -> scan(ctx, false))
                                .then(CommandManager.literal("register")
                                        .executes(ctx -> scan(ctx, true)))))
                .then(CommandManager.literal("zone")
                        .then(CommandManager.literal("create")
                                .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                        .executes(WatchdogCommand::zoneCreate)))
                        .then(CommandManager.literal("list")
                                .executes(WatchdogCommand::zoneList))
                        .then(CommandManager.literal("delete")
                                .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                        .executes(WatchdogCommand::zoneDelete)))
                        .then(CommandManager.literal("rescan")
                                .then(CommandManager.argument("name", StringArgumentType.greedyString())
                                        .executes(WatchdogCommand::zoneRescan))))
                .then(CommandManager.literal("pos1").executes(WatchdogCommand::pos1))
                .then(CommandManager.literal("pos2").executes(WatchdogCommand::pos2))
                .then(CommandManager.literal("help").executes(WatchdogCommand::help))
                .then(CommandManager.literal("list").executes(WatchdogCommand::list))
                .then(CommandManager.literal("status").executes(WatchdogCommand::status))
                .then(CommandManager.literal("clear").executes(WatchdogCommand::clear)));
    }

    private static ConfigManager.TargetConfig findTarget(String type, BlockPos pos) {
        return ConfigManager.getConfig().targets.stream()
                .filter(tc -> tc.type.equalsIgnoreCase(type)
                        && tc.x == pos.getX() && tc.y == pos.getY() && tc.z == pos.getZ())
                .findFirst().orElse(null);
    }

    private static WatchdogZone findZoneByName(net.minecraft.server.MinecraftServer server, String name) {
        ZoneStore store = ZoneStore.get(server);
        for (WatchdogZone z : store.zones.values()) {
            if (z.name.equalsIgnoreCase(name)) return z;
        }
        return null;
    }

    private static String ownerName(ServerCommandSource src) {
        return src.getPlayer() != null ? src.getPlayer().getName().getString() : "";
    }

    private static String ownerUuid(ServerCommandSource src) {
        return src.getPlayer() != null ? src.getPlayer().getUuidAsString() : "";
    }

    // ===== ZONE CREATE =====
    private static int zoneCreate(CommandContext<ServerCommandSource> ctx)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        ServerPlayerEntity player = src.getPlayer();
        if (player == null) {
            src.sendError(Text.literal("§c[WatchDog] §rPlayer-only command."));
            return 0;
        }
        SelectionData sel = SelectionManager.get(player.getUuid());
        if (!sel.isComplete()) {
            src.sendError(Text.literal(
                    "§c[WatchDog] §rNo selection. Use §e/watchdog pos1§r and §e/watchdog pos2§r first."));
            return 0;
        }
        long volume = sel.volume();
        if (volume > MAX_ZONE_VOLUME) {
            src.sendError(Text.literal(
                    "§c[WatchDog] §rZone too large: §e" + volume +
                    "§r blocks (max §e" + MAX_ZONE_VOLUME + "§r)."));
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "name");
        if (findZoneByName(src.getServer(), name) != null) {
            src.sendError(Text.literal("§c[WatchDog] §rZone '" + name + "' already exists."));
            return 0;
        }

        WatchdogZone zone = new WatchdogZone();
        zone.id = UUID.randomUUID().toString();
        zone.name = name;
        zone.dimension = src.getWorld().getRegistryKey();
        zone.pos1 = sel.min();
        zone.pos2 = sel.max();
        zone.owner = player.getUuidAsString();
        zone.ownerName = player.getName().getString();

        ZoneStore store = ZoneStore.get(src.getServer());
        store.zones.put(zone.id, zone);
        store.markDirty();

        RegionScanner.schedule(zone, src.getWorld());
        ZoneNetworkHandler.sendZoneData(src.getServer(), player);

        final long volFinal = volume;
        src.sendFeedback(() -> Text.literal(
                "§a[WatchDog] §rZone '§b" + name + "§r' created. Scanning §e" +
                volFinal + "§r blocks (batched)..."), true);
        src.sendFeedback(() -> Text.literal(
                "§7Press §eF9§7 to open the zone GUI."), false);
        return 1;
    }

    // ===== ZONE LIST =====
    private static int zoneList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        ZoneStore store = ZoneStore.get(src.getServer());
        if (store.zones.isEmpty()) {
            src.sendFeedback(() -> Text.literal("§7No zones configured."), false);
            return 0;
        }
        src.sendFeedback(() ->
                Text.literal("§a[WatchDog] §rZones (" + store.zones.size() + "):"), false);
        for (WatchdogZone z : store.zones.values()) {
            String line = "§7 - §b" + z.name + "§r @ " + z.pos1.toShortString()
                    + " → " + z.pos2.toShortString()
                    + " §7(containers=" + z.containers.size()
                    + ", blocks=" + z.blockSummary.size()
                    + (z.scanning ? ", §eSCANNING" : "") + "§7)";
            src.sendFeedback(() -> Text.literal(line), false);
        }
        return 1;
    }

    // ===== ZONE DELETE =====
    private static int zoneDelete(CommandContext<ServerCommandSource> ctx)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "name");
        ZoneStore store = ZoneStore.get(src.getServer());
        WatchdogZone zone = findZoneByName(src.getServer(), name);
        if (zone == null) {
            src.sendError(Text.literal("§c[WatchDog] §rZone '" + name + "' not found."));
            return 0;
        }
        store.zones.remove(zone.id);
        store.markDirty();
        if (src.getPlayer() != null) {
            ZoneNetworkHandler.sendZoneData(src.getServer(), src.getPlayer());
        }
        src.sendFeedback(() -> Text.literal(
                "§a[WatchDog] §rZone '§b" + name + "§r' deleted."), true);
        return 1;
    }

    // ===== ZONE RESCAN =====
    private static int zoneRescan(CommandContext<ServerCommandSource> ctx)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "name");
        WatchdogZone zone = findZoneByName(src.getServer(), name);
        if (zone == null) {
            src.sendError(Text.literal("§c[WatchDog] §rZone '" + name + "' not found."));
            return 0;
        }
        ServerWorld world = src.getServer().getWorld(zone.dimension);
        if (world == null) {
            src.sendError(Text.literal("§c[WatchDog] §rWorld not loaded."));
            return 0;
        }
        RegionScanner.schedule(zone, world);
        if (src.getPlayer() != null) {
            ZoneNetworkHandler.sendZoneData(src.getServer(), src.getPlayer());
        }
        src.sendFeedback(() -> Text.literal(
                "§a[WatchDog] §rRescanning zone '§b" + name + "§r'..."), true);
        return 1;
    }

    // ===== ADD REGION (legacy) =====
    private static int addRegion(CommandContext<ServerCommandSource> ctx, String label)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        ServerPlayerEntity player = src.getPlayer();
        if (player == null) {
            src.sendError(Text.literal("§c[WatchDog] §rPlayer-only command."));
            return 0;
        }
        SelectionData data = SelectionManager.get(player.getUuid());
        if (!data.isComplete()) {
            src.sendError(Text.literal(
                    "§c[WatchDog] §rNo selection. Use §e/watchdog pos1§r and §e/watchdog pos2§r first."));
            return 0;
        }
        BlockPos min = data.min(), max = data.max();
        long volume = data.volume();
        if (volume > MAX_REGION_VOLUME) {
            src.sendError(Text.literal(
                    "§c[WatchDog] §rRegion too large: §e" + volume +
                    "§r blocks (max §e" + MAX_REGION_VOLUME + "§r)."));
            return 0;
        }
        String dim = src.getWorld().getRegistryKey().getValue().toString();
        ConfigManager.TargetConfig tc = new ConfigManager.TargetConfig(
                dim, min, max, "region", label, ownerUuid(src));
        tc.ownerName = ownerName(src);
        ConfigManager.getConfig().targets.add(tc);
        ConfigManager.save();
        WatchdogManager.reloadMonitors();
        String name = label.isEmpty() ? "region@" + min.toShortString() : label;
        src.sendFeedback(() -> Text.literal(
                "§a[WatchDog] §rRegion monitor added: §b" + name +
                "§r (§e" + volume + "§r blocks)"), true);
        return 1;
    }

    // ===== SCAN =====
    private static int scan(CommandContext<ServerCommandSource> ctx, boolean register)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "name");
        ConfigManager.TargetConfig region = ConfigManager.getConfig().targets.stream()
                .filter(tc -> "region".equals(tc.type) && tc.label.equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (region == null) {
            src.sendError(Text.literal(
                    "§c[WatchDog] §rNo region named '" + name + "'. Use §e/watchdog list§r."));
            return 0;
        }
        Identifier dimId = Identifier.tryParse(region.dimension);
        if (dimId == null) {
            src.sendError(Text.literal("§c[WatchDog] §rInvalid dimension."));
            return 0;
        }
        ServerWorld world = src.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, dimId));
        if (world == null) {
            src.sendError(Text.literal("§c[WatchDog] §rWorld not loaded."));
            return 0;
        }
        BlockPos min = new BlockPos(
                Math.min(region.x, region.x2),
                Math.min(region.y, region.y2),
                Math.min(region.z, region.z2));
        BlockPos max = new BlockPos(
                Math.max(region.x, region.x2),
                Math.max(region.y, region.y2),
                Math.max(region.z, region.z2));

        List<BlockPos> containers = new ArrayList<>();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (world.getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false) == null) continue;
                for (int y = min.getY(); y <= max.getY(); y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    Block b = world.getBlockState(pos).getBlock();
                    if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST
                            || b == Blocks.BARREL || b == Blocks.HOPPER
                            || b instanceof ShulkerBoxBlock) {
                        containers.add(pos);
                    }
                }
            }
        }

        if (containers.isEmpty()) {
            src.sendFeedback(() -> Text.literal(
                    "§e[WatchDog] §rNo storage containers found in region §b" + name), false);
            return 0;
        }

        final int total = containers.size();
        src.sendFeedback(() -> Text.literal(
                "§a[WatchDog] §rFound §e" + total + "§r container(s):"), false);

        int registered = 0;
        for (BlockPos pos : containers) {
            if (register) {
                boolean exists = ConfigManager.getConfig().targets.stream()
                        .anyMatch(tc -> tc.type.equals("storage")
                                && tc.x == pos.getX() && tc.y == pos.getY() && tc.z == pos.getZ());
                if (!exists) {
                    ConfigManager.TargetConfig newTc = new ConfigManager.TargetConfig(
                            region.dimension, pos, "storage", "", region.owner);
                    newTc.ownerName = region.ownerName;
                    ConfigManager.getConfig().targets.add(newTc);
                    registered++;
                }
            }
            String line = (register ? "§a+ " : "§7 - ") + "§b" + pos.toShortString();
            src.sendFeedback(() -> Text.literal(line), false);
        }

        if (register) {
            if (registered > 0) {
                ConfigManager.save();
                WatchdogManager.reloadMonitors();
                final int count = registered;
                src.sendFeedback(() -> Text.literal(
                        "§a[WatchDog] §rRegistered §e" + count + "§r new storage monitor(s)."), true);
            } else {
                src.sendFeedback(() -> Text.literal(
                        "§e[WatchDog] §rAll containers already registered."), false);
            }
        } else {
            src.sendFeedback(() -> Text.literal(
                    "§7Use §e/watchdog scan " + name + " register§r to add them."), false);
        }
        return 1;
    }

    // ===== POS1 / POS2 =====
    private static int pos1(CommandContext<ServerCommandSource> ctx) { return setPos(ctx, true); }
    private static int pos2(CommandContext<ServerCommandSource> ctx) { return setPos(ctx, false); }

    private static int setPos(CommandContext<ServerCommandSource> ctx, boolean isPos1) {
        ServerCommandSource src = ctx.getSource();
        ServerPlayerEntity player = src.getPlayer();
        if (player == null) {
            src.sendError(Text.literal("§c[WatchDog] §rPlayer-only command."));
            return 0;
        }
        HitResult hit = player.raycast(100.0, 1.0f, false);
        if (!(hit instanceof BlockHitResult bhr)) {
            src.sendError(Text.literal("§c[WatchDog] §rNo block in sight (max 100 blocks)."));
            return 0;
        }
        BlockPos pos = bhr.getBlockPos();
        if (isPos1) SelectionManager.setPos1(player.getUuid(), pos);
        else        SelectionManager.setPos2(player.getUuid(), pos);

        String lbl = isPos1 ? "Pos1" : "Pos2";
        src.sendFeedback(() -> Text.literal(
                "§e[WatchDog] §r" + lbl + " set to §b" + pos.toShortString()), false);

        SelectionData data = SelectionManager.get(player.getUuid());
        if (data.isComplete()) {
            BlockPos mn = data.min(), mx = data.max();
            src.sendFeedback(() -> Text.literal(
                    "§a[WatchDog] §rSelection: §b" + mn.toShortString() +
                    "§r → §b" + mx.toShortString() +
                    "§r (§e" + data.volume() + "§r blocks)"), false);
            src.sendFeedback(() -> Text.literal(
                    "§a[WatchDog] §rCreate zone with §e/watchdog zone create <name>"), false);
        }
        return 1;
    }

    // ===== INSPECT =====
    private static int inspect(CommandContext<ServerCommandSource> ctx)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        BlockPos pos = BlockPosArgumentType.getBlockPos(ctx, "pos");
        BlockEntity be = src.getWorld().getBlockEntity(pos);
        if (!(be instanceof Inventory inv)) {
            src.sendError(Text.literal("§c[WatchDog] §rNo container at " + pos.toShortString()));
            return 0;
        }
        var breakdown = InventoryScanner.getItemBreakdown(inv);
        if (breakdown.isEmpty()) {
            src.sendFeedback(() -> Text.literal(
                    "§e[WatchDog] §rContainer at §b" + pos.toShortString() +
                    "§r is empty."), false);
            return 1;
        }
        src.sendFeedback(() -> Text.literal(
                "§a[WatchDog] §rContents of §b" + pos.toShortString() + "§r:"), false);
        breakdown.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .forEach(e -> {
                    String name = e.getKey().replace("minecraft:", "");
                    src.sendFeedback(() -> Text.literal(
                            "§7 - §b" + name + "§r × §e" + e.getValue()), false);
                });
        return 1;
    }

    // ===== ASSIGN =====
    private static int assign(CommandContext<ServerCommandSource> ctx)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String type = StringArgumentType.getString(ctx, "type").toLowerCase();
        BlockPos pos = BlockPosArgumentType.getBlockPos(ctx, "pos");
        String item = StringArgumentType.getString(ctx, "item").toLowerCase();

        var tc = findTarget(type, pos);
        if (tc == null) {
            src.sendError(Text.literal(
                    "§c[WatchDog] §rNo target at " + pos.toShortString() +
                    " with type '" + type + "'. Use §e/watchdog list§r."));
            return 0;
        }
        if (tc.filterItems == null) tc.filterItems = new ArrayList<>();

        if (item.equals("clear") || item.equals("none")) {
            tc.filterItems.clear();
            ConfigManager.save();
            WatchdogManager.reloadMonitors();
            src.sendFeedback(() -> Text.literal(
                    "§a[WatchDog] §rAssignment cleared."), true);
            return 1;
        }

        String full = item.contains(":") ? item : "minecraft:" + item;
        tc.filterItems.clear();
        tc.filterItems.add(full);
        ConfigManager.save();
        WatchdogManager.reloadMonitors();
        src.sendFeedback(() -> Text.literal(
                "§a[WatchDog] §rExpected item set to §b" + full +
                "§r. Warns if any other item is present."), true);
        return 1;
    }

    // ===== HELP =====
    private static int help(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        src.sendFeedback(() -> Text.literal("§a[WatchDog] §rCommands:"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog pos1§r | §epos2§r — raycast set corners"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog zone create <name>§r — create persistent zone"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog zone list§r | §edelete§r | §erescan"), false);
        src.sendFeedback(() -> Text.literal("§7  F9 opens the zone GUI (ghost whitelist, rules)"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog add region <name>§r — legacy region monitor"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog add <type> <pos> [label]§r — point target"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog scan <region> [register]§r — containers in region"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog assign <type> <pos> <item>§r — expected item"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog inspect <pos>§r — show container contents"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog remove <type> <pos>§r — remove target"), false);
        src.sendFeedback(() -> Text.literal("§e/watchdog list§r | §estatus§r | §eclear§r"), false);
        src.sendFeedback(() -> Text.literal("§6Any Axe§r: §7sneak+left = pos1, sneak+right = pos2"), false);
        src.sendFeedback(() -> Text.literal("§6Watchdog Scanner§r: §7left = pos1, right = pos2"), false);
        return 1;
    }

    // ===== ADD (point target) =====
    private static int add(CommandContext<ServerCommandSource> ctx, String label)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String type = StringArgumentType.getString(ctx, "type").toLowerCase();
        BlockPos pos = BlockPosArgumentType.getBlockPos(ctx, "pos");
        if (!TYPES.contains(type) || "region".equals(type)) {
            src.sendError(Text.translatable("command.automation-watchdog.invalid_type",
                    type, String.join(", ", TYPES)));
            return 0;
        }
        BlockEntity be = src.getWorld().getBlockEntity(pos);
        if (be == null) {
            src.sendError(Text.translatable("command.automation-watchdog.no_block_entity",
                    pos.toShortString()));
            return 0;
        }
        if ("activity".equals(type) && !(be instanceof AbstractFurnaceBlockEntity)) {
            src.sendError(Text.translatable("command.automation-watchdog.requires_furnace"));
            return 0;
        }
        if (!"activity".equals(type) && !(be instanceof Inventory)) {
            src.sendError(Text.translatable("command.automation-watchdog.requires_inventory"));
            return 0;
        }
        String dim = src.getWorld().getRegistryKey().getValue().toString();
        ConfigManager.TargetConfig tc = new ConfigManager.TargetConfig(
                dim, pos, type, label, ownerUuid(src));
        tc.ownerName = ownerName(src);
        ConfigManager.getConfig().targets.add(tc);
        ConfigManager.save();
        WatchdogManager.reloadMonitors();
        Text fb = label.isEmpty()
                ? Text.translatable("command.automation-watchdog.added", type, pos.toShortString())
                : Text.translatable("command.automation-watchdog.added_with_label",
                        type, pos.toShortString(), label);
        src.sendFeedback(() -> fb, true);
        return 1;
    }

    // ===== REMOVE =====
    private static int remove(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String type = StringArgumentType.getString(ctx, "type").toLowerCase();
        BlockPos pos = BlockPosArgumentType.getBlockPos(ctx, "pos");
        boolean removed = ConfigManager.getConfig().targets.removeIf(tc ->
                tc.type.equalsIgnoreCase(type) && tc.x == pos.getX()
                        && tc.y == pos.getY() && tc.z == pos.getZ());
        if (!removed) {
            src.sendError(Text.translatable("command.automation-watchdog.not_found"));
            return 0;
        }
        ConfigManager.save();
        WatchdogManager.reloadMonitors();
        Text fb = Text.translatable("command.automation-watchdog.removed",
                type, pos.toShortString());
        src.sendFeedback(() -> fb, true);
        return 1;
    }

    // ===== FILTER (alias for assign) =====
    private static int showFilter(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String type = StringArgumentType.getString(ctx, "type").toLowerCase();
        BlockPos pos = BlockPosArgumentType.getBlockPos(ctx, "pos");
        var tc = findTarget(type, pos);
        if (tc == null) {
            src.sendError(Text.translatable("command.automation-watchdog.not_found"));
            return 0;
        }
        String msg = tc.filterItems == null || tc.filterItems.isEmpty()
                ? "§e[WatchDog] §rFilter: §a(no filter — counts all items)"
                : "§e[WatchDog] §rFilter: §b" + String.join(", ", tc.filterItems);
        src.sendFeedback(() -> Text.literal(msg), false);
        return 1;
    }

    private static int setFilter(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        return assign(ctx);
    }

    // ===== LIST =====
    private static int list(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        var targets = ConfigManager.getConfig().targets;
        if (targets.isEmpty()) {
            src.sendFeedback(() -> Text.translatable("command.automation-watchdog.no_targets"), false);
            return 0;
        }
        src.sendFeedback(() -> Text.translatable("command.automation-watchdog.targets_header",
                targets.size()), false);
        for (var tc : targets) {
            String extra = "";
            if ("region".equals(tc.type)) {
                long vol = (long)(tc.x2 - tc.x + 1) * (tc.y2 - tc.y + 1) * (tc.z2 - tc.z + 1);
                extra = " vol=" + vol;
            }
            if (tc.filterItems != null && !tc.filterItems.isEmpty()) {
                extra += " filter=[" + String.join(",", tc.filterItems) + "]";
            }
            if (tc.ownerName != null && !tc.ownerName.isEmpty()) {
                extra += " by=" + tc.ownerName;
            }
            final String ex = extra;
            Text line = Text.translatable("command.automation-watchdog.target_line",
                    tc.type, String.valueOf(tc.x), String.valueOf(tc.y), String.valueOf(tc.z),
                    tc.dimension + ex);
            if (!tc.label.isEmpty()) {
                line = line.copy().append(Text.literal(" '" + tc.label + "'"));
            }
            final Text fl = line;
            src.sendFeedback(() -> fl, false);
        }
        return 1;
    }

    // ===== STATUS =====
    private static int status(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        var monitors = MonitorRegistry.getMonitors();
        if (monitors.isEmpty()) {
            src.sendFeedback(() -> Text.translatable("command.automation-watchdog.no_monitors"), false);
            return 0;
        }
        for (Monitor m : monitors) {
            MonitorStatus s = m.getStatus();
            src.sendFeedback(() -> Text.translatable("command.automation-watchdog.status_line",
                    m.getName(), s.name()), false);
        }
        return 1;
    }

    // ===== CLEAR =====
    private static int clear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        ConfigManager.getConfig().targets.clear();
        ConfigManager.save();
        AlertManager.clear();
        WatchdogManager.reloadMonitors();
        ProductionHistory h = ProductionHistory.get(src.getServer());
        h.timestamps.clear();
        h.counts.clear();
        h.markDirty();
        src.sendFeedback(() -> Text.literal(
                "§a[WatchDog] §rCleared all targets, monitors, and history."), true);
        return 1;
    }

    private WatchdogCommand() {}
}