package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.AutomationWatchdogClient;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class ClientKeyHandler {
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // F9 → open the ZoneScreen (auto-sends zone request in init())
            while (AutomationWatchdogClient.openDashboardKey.wasPressed()) {
                if (client.player != null) {
                    client.setScreen(new ZoneScreen());
                }
            }

            // Refresh DashboardScreen / HistoryScreen when status payload arrives
            if (ClientDataCache.consumeRefresh()) {
                if (client.currentScreen instanceof DashboardScreen) {
                    client.setScreen(new DashboardScreen());
                } else if (client.currentScreen instanceof HistoryScreen) {
                    client.setScreen(new HistoryScreen());
                }
            }
        });
    }

    private ClientKeyHandler() {}
}