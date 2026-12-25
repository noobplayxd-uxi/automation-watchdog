package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.AutomationWatchdogClient;
import com.noobplayz.automationwatchdog.net.StatusRequestPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;

public final class ClientKeyHandler {

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Open dashboard on keybind press
            while (AutomationWatchdogClient.openDashboardKey.wasPressed()) {
                if (client.player != null) {
                    ClientPlayNetworking.send(new StatusRequestPayload());
                    client.setScreen(new DashboardScreen());
                }
            }

            // Rebuild the current screen when a fresh payload arrives
            if (ClientDataCache.consumeRefresh()) {
                if (client.currentScreen instanceof DashboardScreen) {
                    client.setScreen(new DashboardScreen());
                } else if (client.currentScreen instanceof HistoryScreen) {
                    client.setScreen(new HistoryScreen());
                }
                // MonitorScreen re-reads the cache on each render — no rebuild needed
            }
        });
    }

    private ClientKeyHandler() {}
}