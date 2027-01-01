package com.noobplayz.automationwatchdog.monitors;

import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.data.InventoryScanner;
import com.noobplayz.automationwatchdog.data.ProductionHistory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.HashSet;
import java.util.Set;

public class ProductionMonitor implements Monitor {
    private final MonitorTarget target;
    private MonitorStatus status = MonitorStatus.OK;
    private int lastCount = -1;
    private long lastSampleTime = 0;
    private double itemsPerHour = 0;

    private static final long MIN_SAMPLE_GAP_MS = 1000;

    public ProductionMonitor(MonitorTarget target) {
        this.target = target;
    }

    @Override
    public void check(MinecraftServer server) {
        ServerWorld world = server.getWorld(target.dimension());
        if (world == null) { status = MonitorStatus.ALERT; return; }

        Inventory inv = InventoryScanner.getInventory(world, target.pos());
        if (inv == null) { status = MonitorStatus.ALERT; return; }

        int count = countTracked(inv);
        long now = System.currentTimeMillis();

        if (lastCount >= 0 && lastSampleTime > 0 && now - lastSampleTime >= MIN_SAMPLE_GAP_MS) {
            long dt = now - lastSampleTime;
            int delta = count - lastCount;
            if (delta > 0) {
                itemsPerHour = delta / (dt / 3_600_000.0);
                status = MonitorStatus.OK;
            } else if (delta < 0) {
                // Someone emptied the chest — not a farm stall
                itemsPerHour = 0;
                status = MonitorStatus.OK;
            } else {
                status = MonitorStatus.OK;
            }

            ProductionHistory history = ProductionHistory.get(server);
            history.timestamps.add(now);
            history.counts.add(count);
            history.markDirty();
        }

        lastCount = count;
        lastSampleTime = now;
    }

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

    public double getItemsPerHour() { return itemsPerHour; }

    @Override public String getName() { return "Production [" + target.displayName() + "]"; }
    @Override public MonitorStatus getStatus() { return status; }
    @Override public MonitorTarget getTarget() { return target; }
}