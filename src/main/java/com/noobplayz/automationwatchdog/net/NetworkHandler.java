package com.noobplayz.automationwatchdog.net;

import com.noobplayz.automationwatchdog.client.ClientDataCache;
import com.noobplayz.automationwatchdog.core.MonitorRegistry;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.data.ProductionHistory;
import com.noobplayz.automationwatchdog.monitors.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class NetworkHandler {
    public static final Identifier STATUS_REQUEST_ID =
            new Identifier("automation-watchdog", "status_request");
    public static final Identifier STATUS_RESPONSE_ID =
            new Identifier("automation-watchdog", "status_response");

    public static void registerCommon() {
        ServerPlayNetworking.registerGlobalReceiver(STATUS_REQUEST_ID,
                (server, player, handler, buf, responseSender) -> {
                    server.execute(() -> {
                        StatusResponsePayload response = buildSnapshot(server);
                        PacketByteBuf out = PacketByteBufs.create();
                        response.write(out);
                        ServerPlayNetworking.send(player, STATUS_RESPONSE_ID, out);
                    });
                });
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(STATUS_RESPONSE_ID,
                (client, handler, buf, responseSender) -> {
                    StatusResponsePayload payload = StatusResponsePayload.read(buf);
                    client.execute(() -> ClientDataCache.update(payload));
                });
    }

    private static StatusResponsePayload buildSnapshot(MinecraftServer server) {
        List<StatusResponsePayload.MonitorSnapshot> monitors = new ArrayList<>();
        for (Monitor m : MonitorRegistry.getMonitors()) {
            MonitorTarget t = m.getTarget();
            NbtCompound extra = new NbtCompound();

            extra.putString("owner", t.owner());
            extra.putString("ownerName", t.ownerName());

            if (m instanceof FarmMonitor fm) {
                extra.putInt("itemCount", fm.getLastItemCount());
                extra.putInt("stalledChecks", fm.getStalledChecks());
                extra.putBoolean("unexpectedItems", fm.hasUnexpectedItem());
            } else if (m instanceof StorageMonitor sm) {
                extra.putFloat("fill", sm.getFillPercentage());
                extra.putBoolean("unexpectedItems", sm.hasUnexpectedItem());
            } else if (m instanceof ProductionMonitor pm) {
                extra.putDouble("rate", pm.getItemsPerHour());
            } else if (m instanceof ActivityMonitor am) {
                var st = am.getLastState();
                if (st != null) {
                    extra.putBoolean("hasInput", st.hasInput());
                    extra.putBoolean("hasFuel", st.hasFuel());
                    extra.putBoolean("isLit", st.isLit());
                }
            } else if (m instanceof RegionMonitor rm) {
                NbtCompound blockCounts = new NbtCompound();
                for (var e : rm.getBlockCounts().entrySet()) {
                    blockCounts.putInt(e.getKey(), e.getValue());
                }
                extra.put("blockCounts", blockCounts);
                extra.putInt("totalBlocks", rm.getTotalBlocks());
                extra.putString("suggestedType", rm.getSuggestedType());
                extra.putLong("regionVolume", t.regionVolume());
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