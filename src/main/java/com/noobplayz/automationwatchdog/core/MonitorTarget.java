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
        BlockPos pos2,
        String type,
        String label,
        String owner,        // UUID
        String ownerName,    // display name
        List<String> filterItems
) {
    /** 6-arg — non-region target, no ownerName */
    public MonitorTarget(RegistryKey<World> dimension, BlockPos pos, String type,
                         String label, String owner, List<String> filterItems) {
        this(dimension, pos, null, type, label, owner, "", filterItems);
    }

    /** 7-arg — region target, no ownerName */
    public MonitorTarget(RegistryKey<World> dimension, BlockPos pos, BlockPos pos2,
                         String type, String label, String owner, List<String> filterItems) {
        this(dimension, pos, pos2, type, label, owner, "", filterItems);
    }

    public MonitorTarget {
        if (owner == null) owner = "";
        if (ownerName == null) ownerName = "";
        if (label == null) label = "";
        if (filterItems == null) filterItems = new ArrayList<>();
    }

    public boolean isRegion() { return pos2 != null; }
    public boolean hasOwner() { return !owner.isEmpty(); }
    public boolean isOwner(PlayerEntity player) {
        return hasOwner() && owner.equals(player.getUuidAsString());
    }
    public boolean hasFilter() { return !filterItems.isEmpty(); }

    public BlockPos regionMin() {
        if (pos2 == null) return pos;
        return new BlockPos(
                Math.min(pos.getX(), pos2.getX()),
                Math.min(pos.getY(), pos2.getY()),
                Math.min(pos.getZ(), pos2.getZ()));
    }

    public BlockPos regionMax() {
        if (pos2 == null) return pos;
        return new BlockPos(
                Math.max(pos.getX(), pos2.getX()),
                Math.max(pos.getY(), pos2.getY()),
                Math.max(pos.getZ(), pos2.getZ()));
    }

    public long regionVolume() {
        BlockPos mn = regionMin(), mx = regionMax();
        return (long)(mx.getX() - mn.getX() + 1)
                * (long)(mx.getY() - mn.getY() + 1)
                * (long)(mx.getZ() - mn.getZ() + 1);
    }

    public String displayName() {
        if (label != null && !label.isEmpty()) return label;
        return type + "@" + pos.toShortString();
    }
}