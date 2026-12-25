package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.net.StatusResponsePayload;

public final class ClientDataCache {
    private static volatile StatusResponsePayload latest = null;
    private static volatile boolean refreshPending = false;

    public static void update(StatusResponsePayload payload) {
        latest = payload;
        refreshPending = true;
    }

    public static StatusResponsePayload get() {
        return latest;
    }

    public static boolean consumeRefresh() {
        boolean r = refreshPending;
        refreshPending = false;
        return r;
    }

    private ClientDataCache() {}
}