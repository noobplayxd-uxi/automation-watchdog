package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.core.WatchdogZone;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ClientZoneCache {
    private static volatile Map<String, WatchdogZone> zones = new LinkedHashMap<>();
    private static volatile boolean refreshPending = false;

    public static void setAll(Map<String, WatchdogZone> newZones) {
        zones = newZones;
        refreshPending = true;
    }

    public static Map<String, WatchdogZone> getAll() { return zones; }

    public static WatchdogZone get(String id) { return zones.get(id); }

    public static boolean consumeRefresh() {
        boolean r = refreshPending;
        refreshPending = false;
        return r;
    }

    private ClientZoneCache() {}
}