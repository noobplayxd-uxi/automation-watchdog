package com.noobplayz.automationwatchdog.command;

import com.noobplayz.automationwatchdog.alerts.AlertManager;
import com.noobplayz.automationwatchdog.core.MonitorRegistry;
import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.WatchdogManager;
import com.noobplayz.automationwatchdog.data.ConfigManager;
import com.noobplayz.automationwatchdog.data.ProductionHistory;
import com.noobplayz.automationwatchdog.monitors.Monitor;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.inventory.Inventory;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.List;

public final class WatchdogCommand {
    private static final List<String> TYPES = List.of("farm", "storage", "production", "activity");

    private static final SuggestionProvider<ServerCommandSource> TYPE_SUGGESTIONS =
            (ctx, builder) -> {
                for (String t : TYPES) builder.suggest(t);
                return builder.buildFuture();
            };

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                build(dispatcher));
    }

    private static void build(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("watchdog")
                .requires(src -> src.hasPermissionLevel(2))
                .then(CommandManager.literal("add")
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
                .then(CommandManager.literal("list")
                        .executes(WatchdogCommand::list))
                .then(CommandManager.literal("status")
                        .executes(WatchdogCommand::status))
                .then(CommandManager.literal("clear")
                        .executes(WatchdogCommand::clear)));
    }

    private static int add(CommandContext<ServerCommandSource> ctx, String label)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String type = StringArgumentType.getString(ctx, "type").toLowerCase();
        BlockPos pos = BlockPosArgumentType.getBlockPos(ctx, "pos");

        if (!TYPES.contains(type)) {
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
        ConfigManager.TargetConfig tc = new ConfigManager.TargetConfig(dim, pos, type, label);
        ConfigManager.getConfig().targets.add(tc);
        ConfigManager.save();

        WatchdogManager.reloadMonitors();

        Text feedback = label.isEmpty()
                ? Text.translatable("command.automation-watchdog.added",
                        type, pos.toShortString())
                : Text.translatable("command.automation-watchdog.added_with_label",
                        type, pos.toShortString(), label);
        src.sendFeedback(() -> feedback, true);
        return 1;
    }

    private static int remove(CommandContext<ServerCommandSource> ctx)
            throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        String type = StringArgumentType.getString(ctx, "type").toLowerCase();
        BlockPos pos = BlockPosArgumentType.getBlockPos(ctx, "pos");

        boolean removed = ConfigManager.getConfig().targets.removeIf(tc ->
                tc.type.equalsIgnoreCase(type)
                        && tc.x == pos.getX()
                        && tc.y == pos.getY()
                        && tc.z == pos.getZ());

        if (!removed) {
            src.sendError(Text.translatable("command.automation-watchdog.not_found"));
            return 0;
        }

        ConfigManager.save();
        WatchdogManager.reloadMonitors();

        Text feedback = Text.translatable("command.automation-watchdog.removed",
                type, pos.toShortString());
        src.sendFeedback(() -> feedback, true);
        return 1;
    }

    private static int list(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        var targets = ConfigManager.getConfig().targets;

        if (targets.isEmpty()) {
            src.sendFeedback(() ->
                    Text.translatable("command.automation-watchdog.no_targets"), false);
            return 0;
        }

        src.sendFeedback(() ->
                Text.translatable("command.automation-watchdog.targets_header",
                        targets.size()), false);

        for (var tc : targets) {
            Text line = Text.translatable("command.automation-watchdog.target_line",
                    tc.type,
                    String.valueOf(tc.x), String.valueOf(tc.y), String.valueOf(tc.z),
                    tc.dimension);
            if (!tc.label.isEmpty()) {
                line = line.copy().append(Text.literal(" '" + tc.label + "'"));
            }
            final Text finalLine = line;
            src.sendFeedback(() -> finalLine, false);
        }
        return 1;
    }

    private static int status(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        var monitors = MonitorRegistry.getMonitors();

        if (monitors.isEmpty()) {
            src.sendFeedback(() ->
                    Text.translatable("command.automation-watchdog.no_monitors"), false);
            return 0;
        }

        for (Monitor m : monitors) {
            MonitorStatus s = m.getStatus();
            Text line = Text.translatable("command.automation-watchdog.status_line",
                    m.getName(), s.name());
            src.sendFeedback(() -> line, false);
        }
        return 1;
    }

    private static int clear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();

        ConfigManager.getConfig().targets.clear();
        ConfigManager.save();

        AlertManager.clear();
        WatchdogManager.reloadMonitors();

        ProductionHistory history = ProductionHistory.get(src.getServer());
        history.timestamps.clear();
        history.counts.clear();
        history.markDirty();

        src.sendFeedback(() ->
                Text.literal("§a[WatchDog] §rCleared all targets, monitors, and history."), true);
        return 1;
    }

    private WatchdogCommand() {}
}