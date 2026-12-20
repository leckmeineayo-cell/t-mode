package com.mobabsorb;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Общее состояние "кто в кого превращён". Используется и клиентом, и сервером.
 * Размер хитбокса игрока подменяется на размер моба.
 */
@Mod.EventBusSubscriber(modid = MobAbsorb.MODID)
public final class MorphState {

    /** UUID игрока -> id типа моба, например "minecraft:zombie". */
    public static final Map<UUID, String> MORPHS = new ConcurrentHashMap<>();

    private record Dims(float width, float height) {
    }

    private static final Map<String, Dims> DIMS = new ConcurrentHashMap<>();

    private MorphState() {
    }

    private static Dims dimensions(String id, Level level) {
        Dims cached = DIMS.get(id);
        if (cached != null) {
            return cached;
        }
        Optional<EntityType<?>> type = EntityType.byString(id);
        if (type.isEmpty()) {
            return null;
        }
        Entity entity = type.get().create(level);
        if (entity == null) {
            return null;
        }
        Dims dims = new Dims(entity.getBbWidth(), entity.getBbHeight());
        entity.discard();
        DIMS.put(id, dims);
        return dims;
    }

    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        String id = MORPHS.get(player.getUUID());
        if (id == null) {
            return;
        }
        Dims dims = dimensions(id, player.level());
        if (dims == null) {
            return;
        }
        event.setNewSize(EntityDimensions.scalable(dims.width(), dims.height()));
        event.setNewEyeHeight(dims.height() * 0.85F);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        MORPHS.clear();
    }
}
