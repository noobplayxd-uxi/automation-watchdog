package com.noobplayz.automationwatchdog.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import java.util.ArrayList;
import java.util.List;

public class ProductionHistory extends PersistentState {
    public final List<Long> timestamps = new ArrayList<>();
    public final List<Integer> counts = new ArrayList<>();

    public static ProductionHistory get(MinecraftServer server) {
        return server.getWorld(World.OVERWORLD)
                .getPersistentStateManager()
                .getOrCreate(ProductionHistory::fromNbt, ProductionHistory::new, "automation_watchdog_history");
    }

    public static ProductionHistory fromNbt(NbtCompound tag) {
        ProductionHistory history = new ProductionHistory();
        NbtList timestampsList = tag.getList("Timestamps", 4); // 4 = long
        NbtList countsList = tag.getList("Counts", 3); // 3 = int
        for (int i = 0; i < timestampsList.size(); i++) {
            history.timestamps.add(timestampsList.getLong(i));
            history.counts.add(countsList.getInt(i));
        }
        return history;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList timestampsList = new NbtList();
        NbtList countsList = new NbtList();
        for (int i = 0; i < timestamps.size(); i++) {
            timestampsList.add(net.minecraft.nbt.NbtLong.of(timestamps.get(i)));
            countsList.add(net.minecraft.nbt.NbtInt.of(counts.get(i)));
        }
        nbt.put("Timestamps", timestampsList);
        nbt.put("Counts", countsList);
        return nbt;
    }
}