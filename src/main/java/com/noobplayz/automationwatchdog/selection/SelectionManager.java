package com.noobplayz.automationwatchdog.selection;

import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SelectionManager {
    private static final Map<UUID, SelectionData> selections = new HashMap<>();

    public static SelectionData get(UUID player) {
        return selections.computeIfAbsent(player,
                k -> new SelectionData(null, null));
    }

    public static void setPos1(UUID player, BlockPos pos) {
        SelectionData current = get(player);
        selections.put(player, new SelectionData(pos, current.pos2()));
    }

    public static void setPos2(UUID player, BlockPos pos) {
        SelectionData current = get(player);
        selections.put(player, new SelectionData(current.pos1(), pos));
    }

    public static void clear(UUID player) {
        selections.remove(player);
    }

    private SelectionManager() {}
}