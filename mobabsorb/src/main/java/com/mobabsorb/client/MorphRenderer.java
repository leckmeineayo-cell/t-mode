package com.mobabsorb.client;

import com.mobabsorb.MorphState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.RenderPlayerEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Рисует превращённого игрока как моба: для каждого такого игрока держим
 * "куклу" (обычный объект моба, который не живёт в мире) и подгоняем её
 * позу, повороты и анимацию ног под игрока.
 */
final class MorphRenderer {

    private static final class Dummy {
        String id;
        Level level;
        LivingEntity entity; // null, если такого моба создать не удалось
    }

    private static final Map<UUID, Dummy> DUMMIES = new HashMap<>();

    private MorphRenderer() {
    }

    static void clear() {
        DUMMIES.clear();
    }

    static void forget(UUID uuid) {
        DUMMIES.remove(uuid);
    }

    private static LivingEntity dummyFor(Player player, String id, Level level) {
        Dummy d = DUMMIES.get(player.getUUID());
        if (d != null && d.id.equals(id) && d.level == level) {
            return d.entity;
        }
        d = new Dummy();
        d.id = id;
        d.level = level;
        Optional<EntityType<?>> type = EntityType.byString(id);
        if (type.isPresent()) {
            Entity created = type.get().create(level);
            if (created instanceof LivingEntity living) {
                d.entity = living;
            }
        }
        DUMMIES.put(player.getUUID(), d);
        return d.entity;
    }

    /** Раз в тик: двигаем ноги куклы, когда игрок идёт. */
    static void tick(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        for (Player player : mc.level.players()) {
            String id = MorphState.MORPHS.get(player.getUUID());
            if (id == null) {
                continue;
            }
            LivingEntity dummy = dummyFor(player, id, mc.level);
            if (dummy == null) {
                continue;
            }
            double dx = player.getX() - player.xo;
            double dy = player.getY() - player.yo;
            double dz = player.getZ() - player.zo;
            double dist = player.getAbilities().flying
                    ? Math.sqrt(dx * dx + dy * dy + dz * dz)
                    : Math.sqrt(dx * dx + dz * dz);
            dummy.walkAnimation.update(Math.min((float) dist * 4.0F, 1.0F), 0.4F);
        }
    }

    static void render(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        String id = MorphState.MORPHS.get(player.getUUID());
        if (id == null || player.isInvisible() || player.isSpectator()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LivingEntity dummy = dummyFor(player, id, player.level());
        if (dummy == null) {
            return;
        }

        sync(player, dummy, mc);
        event.setCanceled(true);

        EntityRenderer<?> raw = mc.getEntityRenderDispatcher().getRenderer(dummy);
        @SuppressWarnings("unchecked")
        EntityRenderer<Entity> renderer = (EntityRenderer<Entity>) raw;

        float partial = event.getPartialTick();
        float yaw = Mth.lerp(partial, player.yRotO, player.getYRot());
        renderer.render(dummy, yaw, partial, event.getPoseStack(), event.getMultiBufferSource(),
                event.getPackedLight());
    }

    private static void sync(Player p, LivingEntity d, Minecraft mc) {
        d.setPos(p.getX(), p.getY(), p.getZ());
        d.xo = p.xo;
        d.yo = p.yo;
        d.zo = p.zo;

        d.setYRot(p.getYRot());
        d.yRotO = p.yRotO;
        d.setXRot(p.getXRot());
        d.xRotO = p.xRotO;
        d.yBodyRot = p.yBodyRot;
        d.yBodyRotO = p.yBodyRotO;
        d.yHeadRot = p.yHeadRot;
        d.yHeadRotO = p.yHeadRotO;

        d.tickCount = p.tickCount;
        d.hurtTime = p.hurtTime;
        d.deathTime = p.deathTime;

        d.attackAnim = p.attackAnim;
        d.oAttackAnim = p.oAttackAnim;
        d.swinging = p.swinging;
        d.swingTime = p.swingTime;
        d.swingingArm = p.swingingArm;

        d.setOnGround(p.onGround());
        d.setDeltaMovement(p.getDeltaMovement());

        // Над чужими игроками показываем ник, над собой нет
        d.setCustomName(p.getDisplayName());
        d.setCustomNameVisible(p != mc.player);
    }
}
