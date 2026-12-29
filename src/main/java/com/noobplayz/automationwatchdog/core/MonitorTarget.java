package com.noobplayz.automationwatchdog.core;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

public record MonitorTarget(
        RegistryKey<World> dimension,
        BlockPos pos,
        String type,
        String label,
        String owner,
        List<String> filterItems
) {
    public MonitorTarget {
        if (owner == null) owner = "";
        if (label == null) label = "";
        if (filterItems == null) filterItems = new ArrayList<>();
    }

    public boolean hasOwner() { return !owner.isEmpty(); }

    public boolean isOwner(PlayerEntity player) {
        return hasOwner() && owner.equals(player.getUuidAsString());
    }

    public boolean hasFilter() { return !filterItems.isEmpty(); }

    public String displayName() {
        if (label != null && !label.isEmpty()) return label;
        return type + "@" + pos.toShortString();
    }
}