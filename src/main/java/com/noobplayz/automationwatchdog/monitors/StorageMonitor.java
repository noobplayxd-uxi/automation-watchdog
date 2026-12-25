package com.noobplayz.automationwatchdog.monitors;

import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.data.ConfigManager;
import com.noobplayz.automationwatchdog.data.InventoryScanner;
import net.minecraft.inventory.Inventory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

public class StorageMonitor implements Monitor {
    private final MonitorTarget target;
    private MonitorStatus status = MonitorStatus.OK;
    private float lastFill = 0f;

    public StorageMonitor(MonitorTarget target) {
        this.target = target;
    }

    @Override
    public void check(MinecraftServer server) {
        ServerWorld world = server.getWorld(target.dimension());
        if (world == null) { status = MonitorStatus.ALERT; return; }

        Inventory inv = InventoryScanner.getInventory(world, target.pos());
        if (inv == null) { status = MonitorStatus.ALERT; return; }

        lastFill = InventoryScanner.getFillPercentage(inv);
        float alertPct = ConfigManager.getConfig().storageFullPercent / 100f;
        float warnPct  = ConfigManager.getConfig().storageWarnPercent / 100f;

        if (lastFill >= alertPct)      status = MonitorStatus.ALERT;
        else if (lastFill >= warnPct)  status = MonitorStatus.WARNING;
        else                           status = MonitorStatus.OK;
    }

    public float getFillPercentage() { return lastFill; }

    @Override public String getName() { return "Storage [" + target.displayName() + "]"; }
    @Override public MonitorStatus getStatus() { return status; }
    @Override public MonitorTarget getTarget() { return target; }
}