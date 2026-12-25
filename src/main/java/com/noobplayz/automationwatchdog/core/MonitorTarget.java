package com.noobplayz.automationwatchdog.core;

import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A monitorable target. Immutable, usable as a map key.
 *
 * @param dimension the world the target lives in
 * @param pos       the block position to inspect
 * @param type      "farm" | "storage" | "production" | "activity"
 * @param label     human-readable name for the dashboard
 */
public record MonitorTarget(RegistryKey<World> dimension, BlockPos pos, String type, String label) {

    public String displayName() {
        if (label != null && !label.isEmpty()) return label;
        return type + "@" + pos.toShortString();
    }
}