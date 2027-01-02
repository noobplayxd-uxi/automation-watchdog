package com.noobplayz.automationwatchdog.core;

import com.noobplayz.automationwatchdog.data.ConfigManager;
import com.noobplayz.automationwatchdog.data.ZoneStore;
import com.noobplayz.automationwatchdog.monitors.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public final class WatchdogManager {
    private static int tickCounter = 0;
    private static final int CHECK_INTERVAL = 20;

    public static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Point-monitor checks every 20 ticks
            if (++tickCounter >= CHECK_INTERVAL) {
                tickCounter = 0;
                DetectionEngine.runChecks(server);
                ZoneMonitor.tick(server);
            }
            // Zone scan runs every tick (already batched)
            RegionScanner.tick(server);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ConfigManager.load();
            reloadMonitors();
            resumePendingScans(server);
        });
    }

    private static void resumePendingScans(MinecraftServer server) {
        ZoneStore store = ZoneStore.get(server);
        for (WatchdogZone z : store.zones.values()) {
            if (z.containers.isEmpty() && z.blockSummary.isEmpty() && !z.scanning) {
                ServerWorld world = server.getWorld(z.dimension);
                if (world != null) RegionScanner.schedule(z, world);
            }
        }
    }

    public static void reloadMonitors() {
        MonitorRegistry.clear();
        for (ConfigManager.TargetConfig cfg : ConfigManager.getConfig().targets) {
            MonitorTarget target = cfg.toTarget();
            Monitor monitor = switch (target.type()) {
                case "farm"       -> new FarmMonitor(target);
                case "storage"    -> new StorageMonitor(target);
                case "production" -> new ProductionMonitor(target);
                case "activity"   -> new ActivityMonitor(target);
                case "region"     -> new RegionMonitor(target);
                default           -> null;
            };
            if (monitor != null) MonitorRegistry.register(monitor);
        }
    }

    private WatchdogManager() {}
}