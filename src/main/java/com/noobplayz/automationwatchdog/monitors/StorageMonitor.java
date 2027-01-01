package com.noobplayz.automationwatchdog.monitors;

import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.data.ConfigManager;
import com.noobplayz.automationwatchdog.data.InventoryScanner;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

public class StorageMonitor implements Monitor {
    private final MonitorTarget target;
    private MonitorStatus status = MonitorStatus.OK;
    private float lastFill = 0f;
    private boolean unexpectedItemFound = false;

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
        unexpectedItemFound = hasUnexpectedItems(inv);

        float alertPct = ConfigManager.getConfig().storageFullPercent / 100f;
        float warnPct  = ConfigManager.getConfig().storageWarnPercent / 100f;

        // Priority: ALERT (full) > WARNING (unexpected item OR nearly full) > OK
        if (lastFill >= alertPct) {
            status = MonitorStatus.ALERT;
        } else if (unexpectedItemFound || lastFill >= warnPct) {
            status = MonitorStatus.WARNING;
        } else {
            status = MonitorStatus.OK;
        }
    }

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

    public float getFillPercentage() { return lastFill; }
    public boolean hasUnexpectedItem() { return unexpectedItemFound; }

    @Override public String getName() { return "Storage [" + target.displayName() + "]"; }
    @Override public MonitorStatus getStatus() { return status; }
    @Override public MonitorTarget getTarget() { return target; }
}