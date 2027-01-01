package com.noobplayz.automationwatchdog.monitors;

import com.noobplayz.automationwatchdog.AutomationWatchdog;
import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.data.ConfigManager;
import com.noobplayz.automationwatchdog.data.InventoryScanner;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;

public class FarmMonitor implements Monitor {
    private final MonitorTarget target;
    private MonitorStatus status = MonitorStatus.OK;
    private int lastItemCount = -1;
    private int stalledChecks = 0;
    private boolean unexpectedItemFound = false;

    public FarmMonitor(MonitorTarget target) {
        this.target = target;
    }

    @Override
    public void check(MinecraftServer server) {
        ServerWorld world = server.getWorld(target.dimension());
        if (world == null) { status = MonitorStatus.ALERT; return; }

        Inventory inv = InventoryScanner.getInventory(world, target.pos());
        if (inv == null) { status = MonitorStatus.ALERT; return; }

        // Check for unexpected items first (filter configured + something else in chest)
        unexpectedItemFound = hasUnexpectedItems(inv);
        if (unexpectedItemFound) {
            status = MonitorStatus.WARNING;
            AutomationWatchdog.LOGGER.debug("{} has unexpected items (filter={})",
                    target.displayName(), target.filterItems());
            // Still update baseline counts so stall logic stays fresh
            lastItemCount = countTracked(inv);
            stalledChecks = 0;
            return;
        }

        int current = countTracked(inv);

        if (lastItemCount < 0) {
            // First sample — establish baseline, don't alert
            lastItemCount = current;
            stalledChecks = 0;
            status = MonitorStatus.OK;
            return;
        }

        boolean stranger = isStrangerNearby(server, world);

        // Chest ≥ 90% full — count can't grow; that's a storage problem, not a farm stall
        float fill = InventoryScanner.getFillPercentage(inv);
        if (fill >= 0.9f) {
            stalledChecks = 0;
            status = stranger ? MonitorStatus.WARNING : MonitorStatus.OK;
            lastItemCount = current;
            return;
        }

        if (current != lastItemCount) {
            // Count changed in EITHER direction = activity, not a stall
            stalledChecks = 0;
            status = stranger ? MonitorStatus.WARNING : MonitorStatus.OK;
        } else if (stranger) {
            // No production AND stranger near — suspicious
            status = MonitorStatus.WARNING;
        } else {
            boolean owner = isOwnerNearby(server, world);
            if (owner) {
                // Owner is right there — pause stall counting
                if (stalledChecks > 0) stalledChecks--;
                status = MonitorStatus.OK;
            } else {
                // Nobody nearby — normal stall detection
                stalledChecks++;
                int warn = ConfigManager.getConfig().farmIdleWarnChecks;
                int alert = ConfigManager.getConfig().farmIdleAlertChecks;
                if (stalledChecks >= alert)      status = MonitorStatus.ALERT;
                else if (stalledChecks >= warn)  status = MonitorStatus.WARNING;
            }
        }

        lastItemCount = current;
        AutomationWatchdog.LOGGER.debug("{} -> {} items (stalled {}, fill {})",
                target.displayName(), current, stalledChecks, fill);
    }

    /** True if the filter is set and the chest contains anything NOT in it. */
    private boolean hasUnexpectedItems(Inventory inv) {
        if (!target.hasFilter()) return false;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (stack.isEmpty()) continue;
            Identifier id = Registries.ITEM.getId(stack.getItem());
            if (!target.filterItems().contains(id.toString())) {
                return true;
            }
        }
        return false;
    }

    /** Counts only items in the filter (or all items if no filter). */
    private int countTracked(Inventory inv) {
        if (!target.hasFilter()) return InventoryScanner.countTotalItems(inv);
        Set<Item> allowed = new HashSet<>();
        for (String id : target.filterItems()) {
            Identifier ident = Identifier.tryParse(id);
            if (ident != null) {
                Item item = Registries.ITEM.get(ident);
                if (item != null) allowed.add(item);
            }
        }
        if (allowed.isEmpty()) return InventoryScanner.countTotalItems(inv);
        return InventoryScanner.countItems(inv, allowed);
    }

    private boolean isOwnerNearby(MinecraftServer server, ServerWorld world) {
        if (!target.hasOwner()) return false;
        double r2 = (double) ConfigManager.getConfig().farmProximityRadius
                * ConfigManager.getConfig().farmProximityRadius;
        Vec3d farmPos = Vec3d.of(target.pos());
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.getWorld() != world) continue;
            if (!player.getUuidAsString().equals(target.owner())) continue;
            if (player.getPos().squaredDistanceTo(farmPos) <= r2) return true;
        }
        return false;
    }

    private boolean isStrangerNearby(MinecraftServer server, ServerWorld world) {
        double r2 = (double) ConfigManager.getConfig().farmProximityRadius
                * ConfigManager.getConfig().farmProximityRadius;
        Vec3d farmPos = Vec3d.of(target.pos());
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.getWorld() != world) continue;
            if (target.hasOwner() && player.getUuidAsString().equals(target.owner())) continue;
            if (player.getPos().squaredDistanceTo(farmPos) <= r2) return true;
        }
        return false;
    }

    public int getLastItemCount() { return lastItemCount; }
    public int getStalledChecks() { return stalledChecks; }
    public boolean hasUnexpectedItem() { return unexpectedItemFound; }

    @Override public String getName() { return "Farm [" + target.displayName() + "]"; }
    @Override public MonitorStatus getStatus() { return status; }
    @Override public MonitorTarget getTarget() { return target; }
}