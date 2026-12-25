package com.noobplayz.automationwatchdog.client;

import com.noobplayz.automationwatchdog.AutomationWatchdogClient;
import com.noobplayz.automationwatchdog.net.NetworkHandler;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;

public final class ClientKeyHandler {

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (AutomationWatchdogClient.openDashboardKey.wasPressed()) {
                if (client.player != null) {
                    ClientPlayNetworking.send(NetworkHandler.STATUS_REQUEST_ID,
                            PacketByteBufs.empty());
                    client.setScreen(new DashboardScreen());
                }
            }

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
