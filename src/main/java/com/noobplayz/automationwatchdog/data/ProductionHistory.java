package com.noobplayz.automationwatchdog.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtLong;
import net.minecraft.nbt.NbtInt;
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
                .getOrCreate(ProductionHistory::fromNbt, ProductionHistory::new,
                        "automation_watchdog_history");
    }

    public static ProductionHistory fromNbt(NbtCompound tag) {
        ProductionHistory history = new ProductionHistory();
        NbtList timestampsList = tag.getList("Timestamps", NbtElement.LONG_TYPE);
        NbtList countsList = tag.getList("Counts", NbtElement.INT_TYPE);

        for (int i = 0; i < timestampsList.size(); i++) {
            // NbtList has no getLong(int). Use the element API to preserve full 64-bit values.
            NbtElement e = timestampsList.get(i);
            long ts = (e instanceof NbtLong l) ? l.longValue() : 0L;
            history.timestamps.add(ts);
            history.counts.add(countsList.getInt(i));
        }
        return history;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList timestampsList = new NbtList();
        NbtList countsList = new NbtList();
        for (int i = 0; i < timestamps.size(); i++) {
            timestampsList.add(NbtLong.of(timestamps.get(i)));
            countsList.add(NbtInt.of(counts.get(i)));
        }
        nbt.put("Timestamps", timestampsList);
        nbt.put("Counts", countsList);
        return nbt;
    }
}
