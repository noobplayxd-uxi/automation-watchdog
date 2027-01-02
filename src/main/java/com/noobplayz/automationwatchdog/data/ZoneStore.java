package com.noobplayz.automationwatchdog.data;

import com.noobplayz.automationwatchdog.core.WatchdogZone;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;

import java.util.LinkedHashMap;
import java.util.Map;

public class ZoneStore extends PersistentState {
    public final Map<String, WatchdogZone> zones = new LinkedHashMap<>();

    public static ZoneStore get(MinecraftServer server) {
        return server.getWorld(World.OVERWORLD)
                .getPersistentStateManager()
                .getOrCreate(ZoneStore::fromNbt, ZoneStore::new, "automation_watchdog_zones");
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList list = new NbtList();
        for (WatchdogZone z : zones.values()) list.add(z.toNbt());
        nbt.put("zones", list);
        return nbt;
    }

    public static ZoneStore fromNbt(NbtCompound nbt) {
        ZoneStore s = new ZoneStore();
        NbtList list = nbt.getList("zones", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            WatchdogZone z = WatchdogZone.fromNbt(list.getCompound(i));
            if (z.id != null && !z.id.isEmpty()) s.zones.put(z.id, z);
        }
        return s;
    }
}