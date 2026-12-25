package com.noobplayz.automationwatchdog.net;

import com.noobplayz.automationwatchdog.AutomationWatchdog;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** C2S: "please send me the current monitor snapshot." */
public record StatusRequestPayload() implements CustomPayload {

    public static final CustomPayload.Id<StatusRequestPayload> ID =
            new CustomPayload.Id<>(new Identifier(AutomationWatchdog.MOD_ID, "status_request"));

    public static final PacketCodec<PacketByteBuf, StatusRequestPayload> CODEC =
            PacketCodec.unit(new StatusRequestPayload());

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}