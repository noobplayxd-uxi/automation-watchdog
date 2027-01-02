package com.noobplayz.automationwatchdog.core;

import com.noobplayz.automationwatchdog.data.InventoryScanner;
import com.noobplayz.automationwatchdog.data.ZoneStore;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ZoneMonitor {
    private static final Map<String, Long> lastAlertTime = new HashMap<>();

    public static void tick(MinecraftServer server) {
        ZoneStore store = ZoneStore.get(server);
        for (WatchdogZone zone : store.zones.values()) {
            if (zone.scanning) continue;
            ServerWorld world = server.getWorld(zone.dimension);
            if (world == null) continue;

            if (zone.wrongItemAlert || zone.fullAlert) {
                checkContainers(server, zone, world);
            }
            if (zone.entityAlert) {
                checkIntruders(server, zone, world);
            }
        }
    }

    private static void checkContainers(MinecraftServer server, WatchdogZone zone, ServerWorld world) {
        for (BlockPos pos : zone.containers) {
            if (world.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) == null) continue;
            BlockEntity be = world.getBlockEntity(pos);
            if (!(be instanceof Inventory inv)) continue;

            if (zone.wrongItemAlert) {
                List<String> wl = zone.getWhitelistFor(pos);
                if (wl != null && !wl.isEmpty()) {
                    boolean wrongFound = false;
                    String offendingItem = "";
                    for (int i = 0; i < inv.size(); i++) {
                        ItemStack stack = inv.getStack(i);
                        if (stack.isEmpty()) continue;
                        String itemId = Registries.ITEM.getId(stack.getItem()).toString();
                        if (!wl.contains(itemId)) {
                            wrongFound = true;
                            offendingItem = itemId;
                            break;
                        }
                    }
                    if (wrongFound && canAlert(zone.id, "wrongItem", zone.cooldownSeconds)) {
                        notify(server, zone, "Wrong item (§c" + offendingItem +
                                "§r) in container at §b" + pos.toShortString());
                    }
                }
            }

            if (zone.fullAlert) {
                float fill = InventoryScanner.getFillPercentage(inv);
                if (fill >= 0.9f && canAlert(zone.id, "full", zone.cooldownSeconds)) {
                    notify(server, zone, "Container §b" + pos.toShortString() +
                            "§r is §e" + (int)(fill * 100) + "%§r full");
                }
            }
        }
    }

    private static void checkIntruders(MinecraftServer server, WatchdogZone zone, ServerWorld world) {
        BlockPos mn = zone.min(), mx = zone.max();
        Box box = new Box(mn.getX(), mn.getY(), mn.getZ(),
                          mx.getX() + 1, mx.getY() + 1, mx.getZ() + 1);
        List<ServerPlayerEntity> intruders = world.getEntitiesByClass(
                ServerPlayerEntity.class, box,
                p -> !p.getUuidAsString().equals(zone.owner));
        if (!intruders.isEmpty() && canAlert(zone.id, "intruder", zone.cooldownSeconds)) {
            String names = intruders.size() == 1
                    ? intruders.get(0).getName().getString()
                    : intruders.size() + " players";
            notify(server, zone, "§cIntruder§r near §b" + zone.name + "§r: " + names);
        }
    }

    private static boolean canAlert(String zoneId, String type, int cooldownSeconds) {
        long now = System.currentTimeMillis();
        String key = zoneId + ":" + type;
        Long last = lastAlertTime.get(key);
        if (last != null && now - last < cooldownSeconds * 1000L) return false;
        lastAlertTime.put(key, now);
        return true;
    }

    private static void notify(MinecraftServer server, WatchdogZone zone, String msg) {
        Text t = Text.literal("§e[WatchDog] §r" + msg);
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (p.hasPermissionLevel(2) || p.getUuidAsString().equals(zone.owner)) {
                p.sendMessage(t, false);
            }
        }
    }

    public static void resetCooldowns() {
        lastAlertTime.clear();
    }

    private ZoneMonitor() {}
}