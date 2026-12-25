package com.noobplayz.automationwatchdog.alerts;

import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.monitors.Monitor;
import net.minecraft.server.MinecraftServer;

import java.util.HashMap;
import java.util.Map;

/**
 * Fires a notification only on status *transitions*.
 * Repeats never spam; recovery is also announced.
 */
public final class AlertManager {
    private static final Map<MonitorTarget, MonitorStatus> lastStates = new HashMap<>();

    public static void evaluate(MinecraftServer server, Monitor monitor) {
        MonitorTarget key = monitor.getTarget();
        MonitorStatus current = monitor.getStatus();
        MonitorStatus previous = lastStates.getOrDefault(key, MonitorStatus.OK);

        if (current == previous) {
            return;
        }

        if (current != MonitorStatus.OK) {
            NotificationHandler.sendStatusChange(server, monitor.getName(), current);
        } else {
            NotificationHandler.sendRecovery(server, monitor.getName());
        }

        lastStates.put(key, current);
    }

    /** Forget the last-known state for a target (e.g. after removal). */
    public static void reset(MonitorTarget target) {
        lastStates.remove(target);
    }

    /** Forget all state (e.g. on world unload). */
    public static void clear() {
        lastStates.clear();
    }

    private AlertManager() {}
}