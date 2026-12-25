package com.noobplayz.automationwatchdog.core;

import com.noobplayz.automationwatchdog.AutomationWatchdog;
import com.noobplayz.automationwatchdog.alerts.AlertManager;
import com.noobplayz.automationwatchdog.monitors.Monitor;
import net.minecraft.server.MinecraftServer;

public final class DetectionEngine {
    public static void runChecks(MinecraftServer server) {
        for (Monitor monitor : MonitorRegistry.getMonitors()) {
            try {
                monitor.check(server);
                AlertManager.evaluate(server, monitor);
            } catch (Exception e) {
                // A broken monitor must never bring down the whole loop
                AutomationWatchdog.LOGGER.error("Monitor '{}' threw an exception",
                        monitor.getName(), e);
            }
        }
    }
}