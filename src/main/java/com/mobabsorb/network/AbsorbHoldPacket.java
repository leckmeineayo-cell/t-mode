package com.mobabsorb.network;

import com.mobabsorb.ServerLogic;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

/** Клиент -> сервер: "я держу C и смотрю на моба с таким id" (шлётся каждый тик). */
public final class AbsorbHoldPacket {
    public final int entityId;

    public AbsorbHoldPacket(int entityId) {
        this.entityId = entityId;
    }

    public static void encode(AbsorbHoldPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
    }

    public static AbsorbHoldPacket decode(FriendlyByteBuf buf) {
        return new AbsorbHoldPacket(buf.readVarInt());
    }

    public static void handle(AbsorbHoldPacket msg, CustomPayloadEvent.Context ctx) {
        ServerPlayer sender = ctx.getSender();
        if (sender != null) {
            ServerLogic.onAbsorbHold(sender, msg.entityId);
        }
    }
}
