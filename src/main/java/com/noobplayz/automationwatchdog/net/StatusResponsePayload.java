package com.noobplayz.automationwatchdog.net;

import com.noobplayz.automationwatchdog.AutomationWatchdog;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** S2C: snapshot of all monitors + production history. */
public record StatusResponsePayload(
        List<MonitorSnapshot> monitors,
        List<HistorySample> history
) implements CustomPayload {

    public static final CustomPayload.Id<StatusResponsePayload> ID =
            new CustomPayload.Id<>(new Identifier(AutomationWatchdog.MOD_ID, "status_response"));

    public static final PacketCodec<PacketByteBuf, StatusResponsePayload> CODEC =
            PacketCodec.of(StatusResponsePayload::encode, StatusResponsePayload::decode);

    private static void encode(PacketByteBuf buf, StatusResponsePayload value) {
        buf.writeVarInt(value.monitors.size());
        for (MonitorSnapshot m : value.monitors) {
            buf.writeString(m.name, 256);
            buf.writeString(m.type, 32);
            buf.writeString(m.status, 16);
            buf.writeString(m.dimension, 256);
            buf.writeBlockPos(m.pos);
            buf.writeString(m.label, 256);
            buf.writeNbt(m.extra);
        }
        buf.writeVarInt(value.history.size());
        for (HistorySample h : value.history) {
            buf.writeLong(h.timestamp);
            buf.writeVarInt(h.count);
        }
    }

    private static StatusResponsePayload decode(PacketByteBuf buf) {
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

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }

    public record MonitorSnapshot(
            String name, String type, String status,
            String dimension, BlockPos pos, String label,
            NbtCompound extra
    ) {}

    public record HistorySample(long timestamp, int count) {}
}