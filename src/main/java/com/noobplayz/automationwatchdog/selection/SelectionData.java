package com.noobplayz.automationwatchdog.selection;

import net.minecraft.util.math.BlockPos;

public record SelectionData(BlockPos pos1, BlockPos pos2) {
    public boolean isComplete() {
        return pos1 != null && pos2 != null;
    }

    public BlockPos min() {
        if (!isComplete()) return null;
        return new BlockPos(
                Math.min(pos1.getX(), pos2.getX()),
                Math.min(pos1.getY(), pos2.getY()),
                Math.min(pos1.getZ(), pos2.getZ())
        );
    }

    public BlockPos max() {
        if (!isComplete()) return null;
        return new BlockPos(
                Math.max(pos1.getX(), pos2.getX()),
                Math.max(pos1.getY(), pos2.getY()),
                Math.max(pos1.getZ(), pos2.getZ())
        );
    }

    public long volume() {
        if (!isComplete()) return 0;
        BlockPos mn = min(), mx = max();
        return (long) (mx.getX() - mn.getX() + 1)
                * (long) (mx.getY() - mn.getY() + 1)
                * (long) (mx.getZ() - mn.getZ() + 1);
    }
}