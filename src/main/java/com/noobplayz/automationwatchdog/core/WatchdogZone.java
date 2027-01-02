package com.noobplayz.automationwatchdog.core;

import net.minecraft.nbt.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.*;

public class WatchdogZone {
    public String id = "";
    public String name = "";
    public RegistryKey<World> dimension = World.OVERWORLD;
    public BlockPos pos1;
    public BlockPos pos2;
    public String owner = "";
    public String ownerName = "";

    public Map<String, Integer> blockSummary = new HashMap<>();
    public List<BlockPos> containers = new ArrayList<>();
    public int loadedBlocks = 0;
    public int airBlocks = 0;

    public Map<BlockPos, List<String>> chestWhitelists = new HashMap<>();

    public boolean wrongItemAlert = true;
    public boolean entityAlert = true;
    public boolean fullAlert = false;
    public boolean missingBlockAlert = true;
    public int cooldownSeconds = 10;

    // Transient scan state
    public transient volatile boolean scanning = false;
    public transient volatile int scanProgress = 0;
    public transient volatile int scanTotal = 0;

    public BlockPos min() {
        return new BlockPos(
                Math.min(pos1.getX(), pos2.getX()),
                Math.min(pos1.getY(), pos2.getY()),
                Math.min(pos1.getZ(), pos2.getZ()));
    }

    public BlockPos max() {
        return new BlockPos(
                Math.max(pos1.getX(), pos2.getX()),
                Math.max(pos1.getY(), pos2.getY()),
                Math.max(pos1.getZ(), pos2.getZ()));
    }

    public long volume() {
        BlockPos mn = min(), mx = max();
        return (long)(mx.getX() - mn.getX() + 1)
             * (long)(mx.getY() - mn.getY() + 1)
             * (long)(mx.getZ() - mn.getZ() + 1);
    }

    public List<String> getWhitelistFor(BlockPos pos) {
        return chestWhitelists.getOrDefault(pos, Collections.emptyList());
    }

    private static String encodePos(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    private static BlockPos decodePos(String s) {
        String[] parts = s.split(",");
        if (parts.length != 3) return BlockPos.ORIGIN;
        try {
            return new BlockPos(Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        } catch (NumberFormatException e) {
            return BlockPos.ORIGIN;
        }
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putString("id", id);
        nbt.putString("name", name);
        nbt.putString("dimension", dimension.getValue().toString());
        if (pos1 != null) nbt.putIntArray("pos1",
                new int[]{pos1.getX(), pos1.getY(), pos1.getZ()});
        if (pos2 != null) nbt.putIntArray("pos2",
                new int[]{pos2.getX(), pos2.getY(), pos2.getZ()});
        nbt.putString("owner", owner);
        nbt.putString("ownerName", ownerName);

        NbtCompound summaryNbt = new NbtCompound();
        blockSummary.forEach(summaryNbt::putInt);
        nbt.put("blockSummary", summaryNbt);
        nbt.putInt("loadedBlocks", loadedBlocks);
        nbt.putInt("airBlocks", airBlocks);

        NbtList containersList = new NbtList();
        for (BlockPos p : containers) containersList.add(NbtLong.of(p.asLong()));
        nbt.put("containers", containersList);

        NbtCompound chestWlNbt = new NbtCompound();
        for (Map.Entry<BlockPos, List<String>> e : chestWhitelists.entrySet()) {
            NbtList items = new NbtList();
            for (String s : e.getValue()) {
                if (s != null && !s.isEmpty()) items.add(NbtString.of(s));
            }
            chestWlNbt.put(encodePos(e.getKey()), items);
        }
        nbt.put("chestWhitelists", chestWlNbt);

        nbt.putBoolean("wrongItemAlert", wrongItemAlert);
        nbt.putBoolean("entityAlert", entityAlert);
        nbt.putBoolean("fullAlert", fullAlert);
        nbt.putBoolean("missingBlockAlert", missingBlockAlert);
        nbt.putInt("cooldownSeconds", cooldownSeconds);
        nbt.putBoolean("scanning", scanning);
        nbt.putInt("scanProgress", scanProgress);
        nbt.putInt("scanTotal", scanTotal);
        return nbt;
    }

    public static WatchdogZone fromNbt(NbtCompound nbt) {
        WatchdogZone z = new WatchdogZone();
        z.id = nbt.getString("id");
        z.name = nbt.getString("name");

        Identifier dimId = Identifier.tryParse(nbt.getString("dimension"));
        z.dimension = dimId != null
                ? RegistryKey.of(RegistryKeys.WORLD, dimId) : World.OVERWORLD;

        int[] p1 = nbt.getIntArray("pos1");
        int[] p2 = nbt.getIntArray("pos2");
        if (p1.length == 3) z.pos1 = new BlockPos(p1[0], p1[1], p1[2]);
        if (p2.length == 3) z.pos2 = new BlockPos(p2[0], p2[1], p2[2]);
        if (z.pos1 == null) z.pos1 = BlockPos.ORIGIN;
        if (z.pos2 == null) z.pos2 = BlockPos.ORIGIN;

        z.owner = nbt.getString("owner");
        z.ownerName = nbt.getString("ownerName");

        NbtCompound summaryNbt = nbt.getCompound("blockSummary");
        for (String key : summaryNbt.getKeys()) {
            z.blockSummary.put(key, summaryNbt.getInt(key));
        }
        z.loadedBlocks = nbt.getInt("loadedBlocks");
        z.airBlocks = nbt.getInt("airBlocks");

        NbtList containersList = nbt.getList("containers", NbtElement.LONG_TYPE);
        for (int i = 0; i < containersList.size(); i++) {
            NbtElement e = containersList.get(i);
            if (e instanceof NbtLong l) z.containers.add(BlockPos.fromLong(l.longValue()));
        }

        NbtCompound chestWlNbt = nbt.getCompound("chestWhitelists");
        for (String key : chestWlNbt.getKeys()) {
            BlockPos cp = decodePos(key);
            List<String> items = new ArrayList<>();
            NbtList list = chestWlNbt.getList(key, NbtElement.STRING_TYPE);
            for (int i = 0; i < list.size(); i++) items.add(list.getString(i));
            z.chestWhitelists.put(cp, items);
        }

        z.wrongItemAlert = nbt.getBoolean("wrongItemAlert");
        z.entityAlert = nbt.getBoolean("entityAlert");
        z.fullAlert = nbt.getBoolean("fullAlert");
        z.missingBlockAlert = nbt.getBoolean("missingBlockAlert");
        z.cooldownSeconds = nbt.getInt("cooldownSeconds");
        z.scanning = nbt.getBoolean("scanning");
        z.scanProgress = nbt.getInt("scanProgress");
        z.scanTotal = nbt.getInt("scanTotal");
        return z;
    }
}