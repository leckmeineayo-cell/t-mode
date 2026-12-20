package com.mobabsorb.client;

import com.mobabsorb.MorphState;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Обработка пакетов от сервера. Этот класс загружается только на клиенте. */
public final class ClientPacketHandler {

    private ClientPacketHandler() {
    }

    public static void onAbsorbed(List<String> ids) {
        ClientState.absorbed = new ArrayList<>(ids);
    }

    public static void onMorph(UUID uuid, String id) {
        if (id.isEmpty()) {
            MorphState.MORPHS.remove(uuid);
            MorphRenderer.forget(uuid);
        } else {
            MorphState.MORPHS.put(uuid, id);
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Player player = mc.level.getPlayerByUUID(uuid);
            if (player != null) {
                player.refreshDimensions();
            }
        }
        if (!id.isEmpty() && mc.player != null && mc.player.getUUID().equals(uuid)) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }
}
