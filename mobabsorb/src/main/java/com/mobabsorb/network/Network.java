package com.mobabsorb.network;

import com.mobabsorb.MobAbsorb;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class Network {

    public static final SimpleChannel CHANNEL = ChannelBuilder
            .named(new ResourceLocation(MobAbsorb.MODID, "main"))
            .clientAcceptedVersions((status, versions) -> true)
            .serverAcceptedVersions((status, versions) -> true)
            .networkProtocolVersion(1)
            .simpleChannel();

    private Network() {
    }

    public static void register() {
        int id = 0;

        CHANNEL.messageBuilder(AbsorbHoldPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AbsorbHoldPacket::encode)
                .decoder(AbsorbHoldPacket::decode)
                .consumerMainThread(AbsorbHoldPacket::handle)
                .add();

        CHANNEL.messageBuilder(MorphRequestPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MorphRequestPacket::encode)
                .decoder(MorphRequestPacket::decode)
                .consumerMainThread(MorphRequestPacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncAbsorbedPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncAbsorbedPacket::encode)
                .decoder(SyncAbsorbedPacket::decode)
                .consumerMainThread(SyncAbsorbedPacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncMorphPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncMorphPacket::encode)
                .decoder(SyncMorphPacket::decode)
                .consumerMainThread(SyncMorphPacket::handle)
                .add();
    }

    public static void sendToServer(Object message) {
        CHANNEL.send(message, PacketDistributor.SERVER.noArg());
    }

    public static void sendToPlayer(Object message, ServerPlayer player) {
        CHANNEL.send(message, PacketDistributor.PLAYER.with(player));
    }

    public static void sendToAll(Object message) {
        CHANNEL.send(message, PacketDistributor.ALL.noArg());
    }
}
