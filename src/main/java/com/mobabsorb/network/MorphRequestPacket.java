package com.mobabsorb.network;

import com.mobabsorb.ServerLogic;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

/** Клиент -> сервер: "хочу стать этим мобом" (пустая строка = снова стать человеком). */
public final class MorphRequestPacket {
    public final String typeId;

    public MorphRequestPacket(String typeId) {
        this.typeId = typeId;
    }

    public static void encode(MorphRequestPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.typeId, 256);
    }

    public static MorphRequestPacket decode(FriendlyByteBuf buf) {
        return new MorphRequestPacket(buf.readUtf(256));
    }

    public static void handle(MorphRequestPacket msg, CustomPayloadEvent.Context ctx) {
        ServerPlayer sender = ctx.getSender();
        if (sender != null) {
            ServerLogic.onMorphRequest(sender, msg.typeId);
        }
    }
}
