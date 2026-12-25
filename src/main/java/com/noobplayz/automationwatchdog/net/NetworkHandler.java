package com.noobplayz.automationwatchdog.net;

import com.noobplayz.automationwatchdog.client.ClientDataCache;
import com.noobplayz.automationwatchdog.core.MonitorRegistry;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.data.ProductionHistory;
import com.noobplayz.automationwatchdog.monitors.*;
import net.fabricmc.fabric.api.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;

public final class NetworkHandler {

    /** Register payloads + server-side receiver. Call from ModInitializer. */
    public static void registerCommon() {
        PayloadTypeRegistry.playC2S().register(StatusRequestPayload.ID, StatusRequestPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StatusResponsePayload.ID, StatusResponsePayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(StatusRequestPayload.ID, (payload, context) -> {
            MinecraftServer server = context.player().getServer();
            if (server == null) return;
            server.execute(() -> {
                StatusResponsePayload response = buildSnapshot(server);
                ServerPlayNetworking.send(context.player(), response);
            });
        });
    }

    /** Register client-side receiver. Call from ClientModInitializer. */
    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(StatusResponsePayload.ID, (payload, context) -> {
            ClientDataCache.update(payload);
        });
    }

    private static StatusResponsePayload buildSnapshot(MinecraftServer server) {
        List<StatusResponsePayload.MonitorSnapshot> monitors = new ArrayList<>();
        for (Monitor m : MonitorRegistry.getMonitors()) {
            MonitorTarget t = m.getTarget();
            NbtCompound extra = new NbtCompound();

            if (m instanceof FarmMonitor fm) {
                extra.putInt("itemCount", fm.getLastItemCount());
                extra.putInt("stalledChecks", fm.getStalledChecks());
            } else if (m instanceof StorageMonitor sm) {
                extra.putFloat("fill", sm.getFillPercentage());
            } else if (m instanceof ProductionMonitor pm) {
                extra.putDouble("rate", pm.getItemsPerHour());
            } else if (m instanceof ActivityMonitor am) {
                var st = am.getLastState();
                if (st != null) {
                    extra.putBoolean("hasInput", st.hasInput());
                    extra.putBoolean("hasFuel", st.hasFuel());
                    extra.putBoolean("isLit", st.isLit());
                }
            }

            monitors.add(new StatusResponsePayload.MonitorSnapshot(
                    m.getName(),
                    t.type(),
                    m.getStatus().name(),
                    t.dimension().getValue().toString(),
                    t.pos(),
                    t.label() == null ? "" : t.label(),
                    extra
            ));
        }

        List<StatusResponsePayload.HistorySample> history = new ArrayList<>();
        ProductionHistory hist = ProductionHistory.get(server);
        for (int i = 0; i < hist.timestamps.size(); i++) {
            history.add(new StatusResponsePayload.HistorySample(
                    hist.timestamps.get(i), hist.counts.get(i)));
        }

        return new StatusResponsePayload(monitors, history);
    }

    private NetworkHandler() {}
}