package com.noobplayz.automationwatchdog.core;

import com.noobplayz.automationwatchdog.monitors.Monitor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class MonitorRegistry {
    private static final List<Monitor> monitors = new ArrayList<>();

    public static void register(Monitor monitor) {
        // Avoid duplicates for the same target
        monitors.removeIf(m -> m.getTarget().equals(monitor.getTarget()));
        monitors.add(monitor);
    }

    public static boolean remove(MonitorTarget target) {
        return monitors.removeIf(m -> m.getTarget().equals(target));
    }

    public static void clear() {
        monitors.clear();
    }

    public static List<Monitor> getMonitors() {
        return Collections.unmodifiableList(monitors);
    }
}