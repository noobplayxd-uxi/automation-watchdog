package com.noobplayz.automationwatchdog.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;

public class MonitorData extends PersistentState {
    public int lastProductionCount = 0;
    public long lastCheckTime = 0;

    public static MonitorData get(MinecraftServer server) {
        return server.getWorld(World.OVERWORLD)
                .getPersistentStateManager()
                .getOrCreate(MonitorData::fromNbt, MonitorData::new, "automation_watchdog_data");
    }

    public static MonitorData fromNbt(NbtCompound tag) {
        MonitorData data = new MonitorData();
        data.lastProductionCount = tag.getInt("LastProductionCount");
        data.lastCheckTime = tag.getLong("LastCheckTime");
        return data;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        nbt.putInt("LastProductionCount", this.lastProductionCount);
        nbt.putLong("LastCheckTime", this.lastCheckTime);
        return nbt;
    }
}