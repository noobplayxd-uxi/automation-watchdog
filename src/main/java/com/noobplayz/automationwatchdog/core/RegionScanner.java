package com.noobplayz.automationwatchdog.core;

import com.noobplayz.automationwatchdog.data.ZoneStore;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.BlockState;
import net.minecraft.inventory.Inventory;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class RegionScanner {
    private static final int BATCH_SIZE = 2048;

    public static class ScanTask {
        public final String zoneId;
        public final ServerWorld world;
        public final BlockPos min, max;
        public int curX, curY, curZ;

        public final Map<String, Integer> blockCounts = new HashMap<>();
        public final List<BlockPos> containers = new ArrayList<>();
        public int loaded = 0;
        public int air = 0;
        public int processed = 0;

        public ScanTask(String zoneId, ServerWorld world, BlockPos min, BlockPos max) {
            this.zoneId = zoneId;
            this.world = world;
            this.min = min;
            this.max = max;
            this.curX = min.getX();
            this.curY = min.getY();
            this.curZ = min.getZ();
        }

        /** Returns true when scan is complete. */
        public boolean tick() {
            int processedThisTick = 0;
            while (processedThisTick < BATCH_SIZE) {
                if (curX > max.getX()) return true;

                if (world.getChunk(curX >> 4, curZ >> 4, ChunkStatus.FULL, false) == null) {
                    advance();
                    continue;
                }

                BlockPos pos = new BlockPos(curX, curY, curZ);
                BlockState state = world.getBlockState(pos);
                String id = Registries.BLOCK.getId(state.getBlock()).toString();
                blockCounts.merge(id, 1, Integer::sum);
                loaded++;
                if (state.isAir()) air++;

                if (!state.isAir()) {
                    BlockEntity be = world.getBlockEntity(pos);
                    if (be instanceof Inventory) containers.add(pos.toImmutable());
                }

                processed++;
                processedThisTick++;
                advance();
            }
            return false;
        }

        private void advance() {
            curZ++;
            if (curZ > max.getZ()) {
                curZ = min.getZ();
                curY++;
                if (curY > max.getY()) {
                    curY = min.getY();
                    curX++;
                }
            }
        }
    }

    private static final Map<String, ScanTask> active = new HashMap<>();

    public static void schedule(WatchdogZone zone, ServerWorld world) {
        if (active.containsKey(zone.id)) return;
        ScanTask task = new ScanTask(zone.id, world, zone.min(), zone.max());
        active.put(zone.id, task);
        zone.scanning = true;
        zone.scanProgress = 0;
        zone.scanTotal = (int) zone.volume();
    }

    public static boolean isScanning(String zoneId) {
        return active.containsKey(zoneId);
    }

    public static void tick(MinecraftServer server) {
        if (active.isEmpty()) return;
        ZoneStore store = ZoneStore.get(server);
        Iterator<Map.Entry<String, ScanTask>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            ScanTask task = it.next().getValue();
            boolean done = task.tick();
            WatchdogZone zone = store.zones.get(task.zoneId);
            if (zone != null) {
                zone.scanProgress = task.processed;
            }
            if (done) {
                if (zone != null) {
                    zone.blockSummary = new HashMap<>(task.blockCounts);
                    zone.containers = new ArrayList<>(task.containers);
                    zone.loadedBlocks = task.loaded;
                    zone.airBlocks = task.air;
                    zone.scanning = false;
                    zone.scanProgress = (int) zone.volume();
                }
                it.remove();
                store.markDirty();
            }
        }
    }

    private RegionScanner() {}
}