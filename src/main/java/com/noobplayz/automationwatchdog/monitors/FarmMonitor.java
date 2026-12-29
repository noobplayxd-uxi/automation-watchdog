package com.noobplayz.automationwatchdog.monitors;

import com.noobplayz.automationwatchdog.AutomationWatchdog;
import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.data.ConfigManager;
import com.noobplayz.automationwatchdog.data.InventoryScanner;
import net.minecraft.inventory.Inventory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public class FarmMonitor implements Monitor {
    private final MonitorTarget target;
    private MonitorStatus status = MonitorStatus.OK;
    private int lastItemCount = -1;
    private int stalledChecks = 0;

    public FarmMonitor(MonitorTarget target) {
        this.target = target;
    }

    @Override
    public void check(MinecraftServer server) {
        ServerWorld world = server.getWorld(target.dimension());
        if (world == null) {
            status = MonitorStatus.ALERT;
            return;
        }

        Inventory inv = InventoryScanner.getInventory(world, target.pos());
        if (inv == null) {
            status = MonitorStatus.ALERT;
            return;
        }

        int current = InventoryScanner.countTotalItems(inv);

        if (lastItemCount < 0) {
            // First sample — record baseline, don't alert
            lastItemCount = current;
            stalledChecks = 0;
            status = MonitorStatus.OK;
            return;
        }

        if (current != lastItemCount) {
            // Count changed in EITHER direction = activity.
            // Increase = production, decrease = pickup/drain.
            // Neither is a stall.
            stalledChecks = 0;
            status = MonitorStatus.OK;
        } else {
            // Count unchanged — possible stall
            stalledChecks++;
            int warn = ConfigManager.getConfig().farmIdleWarnChecks;
            int alert = ConfigManager.getConfig().farmIdleAlertChecks;
            if (stalledChecks >= alert) {
                status = MonitorStatus.ALERT;
            } else if (stalledChecks >= warn) {
                status = MonitorStatus.WARNING;
            }
        }

        lastItemCount = current;
        AutomationWatchdog.LOGGER.debug("{} -> {} items (stalled {} checks)",
                target.displayName(), current, stalledChecks);
    }

    public int getLastItemCount() { return lastItemCount; }
    public int getStalledChecks() { return stalledChecks; }

    @Override public String getName() { return "Farm [" + target.displayName() + "]"; }
    @Override public MonitorStatus getStatus() { return status; }
    @Override public MonitorTarget getTarget() { return target; }
}