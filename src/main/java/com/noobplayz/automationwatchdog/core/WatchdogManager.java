package com.noobplayz.automationwatchdog.core;

import com.noobplayz.automationwatchdog.data.ConfigManager;
import com.noobplayz.automationwatchdog.monitors.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public final class WatchdogManager {
    private static int tickCounter = 0;
    private static final int CHECK_INTERVAL = 20; // once per second

    public static void initialize() {
        // Drive the detection loop
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++tickCounter >= CHECK_INTERVAL) {
                tickCounter = 0;
                DetectionEngine.runChecks(server);
            }
        });

        // Load config + build monitor list when the server is ready
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ConfigManager.load();
            reloadMonitors();
        });
    }

    /** Clears and re-registers all monitors from the current config. */
    public static void reloadMonitors() {
        MonitorRegistry.clear();
        for (ConfigManager.TargetConfig cfg : ConfigManager.getConfig().targets) {
            MonitorTarget target = cfg.toTarget();
            Monitor monitor = switch (target.type()) {
                case "farm"       -> new FarmMonitor(target);
                case "storage"    -> new StorageMonitor(target);
                case "production" -> new ProductionMonitor(target);
                case "activity"   -> new ActivityMonitor(target);
                default           -> null;
            };
            if (monitor != null) {
                MonitorRegistry.register(monitor);
            }
        }
    }
}