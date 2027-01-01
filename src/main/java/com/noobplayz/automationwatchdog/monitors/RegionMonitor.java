package com.noobplayz.automationwatchdog.monitors;

import com.noobplayz.automationwatchdog.core.MonitorStatus;
import com.noobplayz.automationwatchdog.core.MonitorTarget;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.HashMap;
import java.util.Map;

public class RegionMonitor implements Monitor {
    private final MonitorTarget target;
    private MonitorStatus status = MonitorStatus.OK;
    private Map<String, Integer> blockCounts = new HashMap<>();
    private int totalBlocks = 0;
    private String suggestedType = "Unknown";

    public RegionMonitor(MonitorTarget target) {
        this.target = target;
    }

    @Override
    public void check(MinecraftServer server) {
        ServerWorld world = server.getWorld(target.dimension());
        if (world == null) { status = MonitorStatus.ALERT; return; }

        BlockPos min = target.regionMin();
        BlockPos max = target.regionMax();

        Map<String, Integer> counts = new HashMap<>();
        int total = 0;

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (world.getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false) == null) continue;
                for (int y = min.getY(); y <= max.getY(); y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = world.getBlockState(pos);
                    Identifier id = Registries.BLOCK.getId(state.getBlock());
                    counts.merge(id.toString(), 1, Integer::sum);
                    total++;
                }
            }
        }

        this.blockCounts = counts;
        this.totalBlocks = total;
        this.suggestedType = suggestType(counts);
        // Never warn just because chunks were unloaded or region empty
        this.status = MonitorStatus.OK;
    }

    private String suggestType(Map<String, Integer> counts) {
        int sugarCane = counts.getOrDefault("minecraft:sugar_cane", 0);
        int bamboo    = counts.getOrDefault("minecraft:bamboo", 0);
        int cactus    = counts.getOrDefault("minecraft:cactus", 0);
        int wheat     = counts.getOrDefault("minecraft:wheat", 0);
        int carrots   = counts.getOrDefault("minecraft:carrots", 0);
        int potatoes  = counts.getOrDefault("minecraft:potatoes", 0);
        int beetroot  = counts.getOrDefault("minecraft:beetroots", 0);
        int melonStem = counts.getOrDefault("minecraft:melon_stem", 0);
        int pumpkinStem = counts.getOrDefault("minecraft:pumpkin_stem", 0);

        if (sugarCane >= 10) return "Sugarcane farm";
        if (bamboo >= 10) return "Bamboo farm";
        if (cactus >= 10) return "Cactus farm";
        if (wheat >= 20) return "Wheat farm";
        if (carrots >= 20) return "Carrot farm";
        if (potatoes >= 20) return "Potato farm";
        if (beetroot >= 20) return "Beetroot farm";
        if (melonStem >= 5) return "Melon farm";
        if (pumpkinStem >= 5) return "Pumpkin farm";
        return "Unknown";
    }

    public Map<String, Integer> getBlockCounts() { return blockCounts; }
    public int getTotalBlocks() { return totalBlocks; }
    public String getSuggestedType() { return suggestedType; }

    @Override public String getName() { return "Region [" + target.displayName() + "]"; }
    @Override public MonitorStatus getStatus() { return status; }
    @Override public MonitorTarget getTarget() { return target; }
}