package com.mobabsorb.network;

import com.mobabsorb.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.event.network.CustomPayloadEvent;

import java.util.UUID;

/** Сервер -> клиент: в кого сейчас превращён игрок (пустая строка = в человека). */
public final class SyncMorphPacket {
    public final UUID player;
    public final String typeId;

    public SyncMorphPacket(UUID player, String typeId) {
        this.player = player;
        this.typeId = typeId;
    }

    public static void encode(SyncMorphPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.player);
        buf.writeUtf(msg.typeId, 256);
    }

    public static SyncMorphPacket decode(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        String type = buf.readUtf(256);
        return new SyncMorphPacket(id, type);
    }

    public static void handle(SyncMorphPacket msg, CustomPayloadEvent.Context ctx) {
        ClientPacketHandler.onMorph(msg.player, msg.typeId);
    }
}
