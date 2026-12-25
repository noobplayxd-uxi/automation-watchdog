package com.noobplayz.automationwatchdog.monitors;

import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import com.noobplayz.automationwatchdog.data.InventoryScanner;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

/**
 * Watches a machine (currently furnace-like block entities) and flags
 * failure states:
 *   - has input + fuel, but not burning  -> ALERT (machine failed)
 *   - has input, no fuel, not burning    -> WARNING (fuel empty)
 *   - otherwise                          -> OK
 */
public class ActivityMonitor implements Monitor {
    private final MonitorTarget target;
    private MonitorStatus status = MonitorStatus.OK;
    private InventoryScanner.FurnaceState lastState;

    public ActivityMonitor(MonitorTarget target) {
        this.target = target;
    }

    @Override
    public void check(MinecraftServer server) {
        ServerWorld world = server.getWorld(target.dimension());
        if (world == null) { status = MonitorStatus.ALERT; return; }

        InventoryScanner.FurnaceState state =
                InventoryScanner.getFurnaceState(world, target.pos());
        if (state == null) {
            // Block isn't a furnace-shaped machine
            status = MonitorStatus.ALERT;
            return;
        }
        lastState = state;

        if (state.hasInput() && state.hasFuel() && !state.isLit()) {
            status = MonitorStatus.ALERT;   // fuel + input but not burning → broken
        } else if (state.hasInput() && !state.hasFuel() && !state.isLit()) {
            status = MonitorStatus.WARNING; // needs refuel
        } else {
            status = MonitorStatus.OK;
        }
    }

    public InventoryScanner.FurnaceState getLastState() { return lastState; }

    @Override public String getName() { return "Activity [" + target.displayName() + "]"; }
    @Override public MonitorStatus getStatus() { return status; }
    @Override public MonitorTarget getTarget() { return target; }
}