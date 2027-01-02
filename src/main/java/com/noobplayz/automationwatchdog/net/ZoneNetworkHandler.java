package com.noobplayz.automationwatchdog.net;

import com.noobplayz.automationwatchdog.client.ClientZoneCache;
import com.noobplayz.automationwatchdog.core.RegionScanner;
import com.noobplayz.automationwatchdog.core.WatchdogZone;
import com.noobplayz.automationwatchdog.core.ZoneMonitor;
import com.noobplayz.automationwatchdog.data.ZoneStore;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ZoneNetworkHandler {
    public static final Identifier REQUEST_ZONE_ID =
            new Identifier("automation-watchdog", "request_zone");
    public static final Identifier RESCAN_ZONE_ID =
            new Identifier("automation-watchdog", "rescan_zone");
    public static final Identifier UPDATE_WHITELIST_ID =
            new Identifier("automation-watchdog", "update_whitelist");
    public static final Identifier UPDATE_RULE_ID =
            new Identifier("automation-watchdog", "update_rule");
    public static final Identifier ZONE_DATA_ID =
            new Identifier("automation-watchdog", "zone_data");

    public static void registerCommon() {
        // Request all zone data
        ServerPlayNetworking.registerGlobalReceiver(REQUEST_ZONE_ID,
                (server, player, handler, buf, response) -> {
                    server.execute(() -> sendZoneData(server, player));
                });

        // Rescan a zone
        ServerPlayNetworking.registerGlobalReceiver(RESCAN_ZONE_ID,
                (server, player, handler, buf, response) -> {
                    String zoneId = buf.readString(256);
                    server.execute(() -> {
                        ZoneStore store = ZoneStore.get(server);
                        WatchdogZone zone = store.zones.get(zoneId);
                        if (zone == null) return;
                        if (!player.hasPermissionLevel(2)
                                && !player.getUuidAsString().equals(zone.owner)) return;
                        ServerWorld world = server.getWorld(zone.dimension);
                        if (world == null) return;
                        RegionScanner.schedule(zone, world);
                        sendZoneData(server, player);
                    });
                });

        // Update whitelist slot
        ServerPlayNetworking.registerGlobalReceiver(UPDATE_WHITELIST_ID,
                (server, player, handler, buf, response) -> {
                    String zoneId = buf.readString(256);
                    BlockPos chestPos = buf.readBlockPos();
                    int slotIndex = buf.readVarInt();
                    String itemId = buf.readString(256);
                    server.execute(() -> {
                        ZoneStore store = ZoneStore.get(server);
                        WatchdogZone zone = store.zones.get(zoneId);
                        if (zone == null) return;
                        if (!player.hasPermissionLevel(2)
                                && !player.getUuidAsString().equals(zone.owner)) return;
                        if (!zone.containers.contains(chestPos)) return;

                        List<String> wl = zone.chestWhitelists.computeIfAbsent(
                                chestPos, k -> new ArrayList<>());
                        while (wl.size() <= slotIndex) wl.add("");
                        wl.set(slotIndex, itemId);
                        while (!wl.isEmpty() && wl.get(wl.size() - 1).isEmpty()) {
                            wl.remove(wl.size() - 1);
                        }
                        store.markDirty();
                        sendZoneData(server, player);
                    });
                });

        // Update rule / cooldown
        ServerPlayNetworking.registerGlobalReceiver(UPDATE_RULE_ID,
                (server, player, handler, buf, response) -> {
                    String zoneId = buf.readString(256);
                    String key = buf.readString(64);
                    String value = buf.readString(64);
                    server.execute(() -> {
                        ZoneStore store = ZoneStore.get(server);
                        WatchdogZone zone = store.zones.get(zoneId);
                        if (zone == null) return;
                        if (!player.hasPermissionLevel(2)
                                && !player.getUuidAsString().equals(zone.owner)) return;
                        boolean b = "true".equalsIgnoreCase(value);
                        switch (key) {
                            case "wrongItemAlert" -> zone.wrongItemAlert = b;
                            case "entityAlert" -> zone.entityAlert = b;
                            case "fullAlert" -> zone.fullAlert = b;
                            case "missingBlockAlert" -> zone.missingBlockAlert = b;
                            case "cooldown" -> {
                                try {
                                    zone.cooldownSeconds = Math.max(1,
                                            Math.min(300, Integer.parseInt(value)));
                                } catch (NumberFormatException ignored) {}
                            }
                        }
                        store.markDirty();
                        sendZoneData(server, player);
                    });
                });
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(ZONE_DATA_ID,
                (client, handler, buf, response) -> {
                    NbtCompound nbt = buf.readNbt();
                    if (nbt == null) return;
                    NbtList list = nbt.getList("zones", NbtElement.COMPOUND_TYPE);
                    Map<String, WatchdogZone> zones = new LinkedHashMap<>();
                    for (int i = 0; i < list.size(); i++) {
                        WatchdogZone z = WatchdogZone.fromNbt(list.getCompound(i));
                        if (z.id != null && !z.id.isEmpty()) zones.put(z.id, z);
                    }
                    client.execute(() -> ClientZoneCache.setAll(zones));
                });
    }

    public static void sendZoneData(MinecraftServer server, ServerPlayerEntity player) {
        ZoneStore store = ZoneStore.get(server);
        NbtCompound nbt = new NbtCompound();
        NbtList list = new NbtList();
        for (WatchdogZone z : store.zones.values()) list.add(z.toNbt());
        nbt.put("zones", list);
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeNbt(nbt);
        ServerPlayNetworking.send(player, ZONE_DATA_ID, buf);
    }

    private ZoneNetworkHandler() {}
}