package com.noobplayz.automationwatchdog.net;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public record StatusResponsePayload(
        List<MonitorSnapshot> monitors,
        List<HistorySample> history
) {
    public void write(PacketByteBuf buf) {
        buf.writeVarInt(monitors.size());
        for (MonitorSnapshot m : monitors) {
            buf.writeString(m.name, 256);
            buf.writeString(m.type, 32);
            buf.writeString(m.status, 16);
            buf.writeString(m.dimension, 256);
            buf.writeBlockPos(m.pos);
            buf.writeString(m.label, 256);
            buf.writeNbt(m.extra);
        }
        buf.writeVarInt(history.size());
        for (HistorySample h : history) {
            buf.writeLong(h.timestamp);
            buf.writeVarInt(h.count);
        }
    }

    public static StatusResponsePayload read(PacketByteBuf buf) {
        int mCount = buf.readVarInt();
        List<MonitorSnapshot> monitors = new ArrayList<>(mCount);
        for (int i = 0; i < mCount; i++) {
            String name = buf.readString(256);
            String type = buf.readString(32);
            String status = buf.readString(16);
            String dim = buf.readString(256);
            BlockPos pos = buf.readBlockPos();
            String label = buf.readString(256);
            NbtCompound extra = buf.readNbt();
            monitors.add(new MonitorSnapshot(name, type, status, dim, pos, label,
                    extra != null ? extra : new NbtCompound()));
        }
        int hCount = buf.readVarInt();
        List<HistorySample> history = new ArrayList<>(hCount);
        for (int i = 0; i < hCount; i++) {
            history.add(new HistorySample(buf.readLong(), buf.readVarInt()));
        }
        return new StatusResponsePayload(monitors, history);
    }

    public record MonitorSnapshot(
            String name, String type, String status,
            String dimension, BlockPos pos, String label,
            NbtCompound extra
    ) {}

    public record HistorySample(long timestamp, int count) {}
}
