package com.mobabsorb;

import com.mobabsorb.network.Network;
import com.mobabsorb.network.SyncAbsorbedPacket;
import com.mobabsorb.network.SyncMorphPacket;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Серверная часть: поглощение мобов, список поглощённых, превращение.
 * Всё работает только у игроков с правами оператора (то есть когда включены читы).
 */
@Mod.EventBusSubscriber(modid = MobAbsorb.MODID)
public final class ServerLogic {

    private static final String KEY = "mobabsorb";
    private static final String K_ABSORBED = "absorbed";
    private static final String K_MORPH = "morph";
    private static final String K_FLY = "fly";
    private static final String K_WATER = "water";
    private static final String K_FIRE = "fire";

    private static final Attribute[] ATTRS = {
            Attributes.MAX_HEALTH,
            Attributes.MOVEMENT_SPEED,
            Attributes.ATTACK_DAMAGE,
            Attributes.ARMOR,
            Attributes.ARMOR_TOUGHNESS,
            Attributes.KNOCKBACK_RESISTANCE
    };

    private static final class Progress {
        int targetId;
        int ticks;
        long lastTick;
        boolean frozen;
    }

    private static final Map<UUID, Progress> PROGRESS = new HashMap<>();

    private ServerLogic() {
    }

    // ------------------------------------------------------------ права

    public static boolean cheats(ServerPlayer player) {
        return player.hasPermissions(MobAbsorb.PERMISSION_LEVEL);
    }

    private static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    // ------------------------------------------------------- поглощение

    public static boolean canAbsorb(Mob mob) {
        return mob.isAlive() && mob.getType() != EntityType.ENDER_DRAGON;
    }

    private static void cancel(ServerPlayer player) {
        Progress p = PROGRESS.remove(player.getUUID());
        if (p == null || !p.frozen) {
            return;
        }
        Entity e = ((ServerLevel) player.level()).getEntity(p.targetId);
        if (e instanceof Mob mob) {
            mob.setNoAi(false);
        }
    }

    public static void onAbsorbHold(ServerPlayer player, int entityId) {
        if (!cheats(player)) {
            cancel(player);
            say(player, "Читы выключены: поглощение недоступно");
            return;
        }

        ServerLevel level = (ServerLevel) player.level();
        Entity target = level.getEntity(entityId);
        if (!(target instanceof Mob mob) || !canAbsorb(mob) || player.distanceTo(mob) > 6.0F) {
            cancel(player);
            return;
        }

        long now = level.getGameTime();
        Progress p = PROGRESS.get(player.getUUID());
        if (p == null || p.targetId != entityId || now - p.lastTick > 3) {
            cancel(player);
            p = new Progress();
            p.targetId = entityId;
            PROGRESS.put(player.getUUID(), p);
        }
        p.lastTick = now;
        p.ticks++;

        if (!mob.isNoAi()) {
            mob.setNoAi(true);
            p.frozen = true;
        }

        double w = mob.getBbWidth();
        double h = mob.getBbHeight();
        double cx = mob.getX();
        double cy = mob.getY() + h * 0.5D;
        double cz = mob.getZ();

        // Моб постепенно "рассыпается" на кусочки
        level.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                cx, cy, cz, 3 + p.ticks / 4, w * 0.4D, h * 0.4D, w * 0.4D, 0.05D);
        if (p.ticks % 5 == 0) {
            level.sendParticles(ParticleTypes.SOUL, cx, cy, cz, 2, w * 0.3D, h * 0.3D, w * 0.3D, 0.02D);
        }

        if (p.ticks >= MobAbsorb.ABSORB_TICKS) {
            PROGRESS.remove(player.getUUID());
            finishAbsorb(player, level, mob);
        }
    }

    private static void finishAbsorb(ServerPlayer player, ServerLevel level, Mob mob) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        Component name = mob.getType().getDescription();

        double w = mob.getBbWidth();
        double h = mob.getBbHeight();
        level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + h * 0.5D, mob.getZ(),
                40, w * 0.5D, h * 0.5D, w * 0.5D, 0.1D);
        level.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + h * 0.5D, mob.getZ(),
                20, w * 0.5D, h * 0.5D, w * 0.5D, 0.08D);
        level.playSound(null, mob.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.6F);

        mob.discard();

        List<String> list = getAbsorbed(player);
        boolean isNew = !list.contains(id);
        if (isNew) {
            list.add(id);
            saveAbsorbed(player, list);
        }
        Network.sendToPlayer(new SyncAbsorbedPacket(list), player);
        player.displayClientMessage(
                Component.literal(isNew ? "Поглощён: " : "Уже в списке: ").append(name), true);
    }

    // ---------------------------------------------------- список в NBT

    public static List<String> getAbsorbed(Player player) {
        ListTag tags = player.getPersistentData().getCompound(KEY).getList(K_ABSORBED, Tag.TAG_STRING);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < tags.size(); i++) {
            out.add(tags.getString(i));
        }
        return out;
    }

    private static void saveAbsorbed(Player player, List<String> list) {
        CompoundTag data = player.getPersistentData();
        CompoundTag root = data.getCompound(KEY);
        ListTag tags = new ListTag();
        for (String s : list) {
            tags.add(StringTag.valueOf(s));
        }
        root.put(K_ABSORBED, tags);
        data.put(KEY, root);
    }

    // ------------------------------------------------------ превращение

    public static void onMorphRequest(ServerPlayer player, String id) {
        if (!cheats(player)) {
            say(player, "Читы выключены: превращение недоступно");
            return;
        }
        if (!id.isEmpty() && !getAbsorbed(player).contains(id)) {
            return;
        }
        setMorph(player, id, true);
    }

    /** id пустой = вернуться в человека. */
    public static void setMorph(ServerPlayer player, String id, boolean adjustHealth) {
        CompoundTag data = player.getPersistentData();
        CompoundTag root = data.getCompound(KEY);

        float oldMax = player.getMaxHealth();
        float ratio = oldMax > 0.0F ? player.getHealth() / oldMax : 1.0F;

        clearEffects(player, root);

        if (id.isEmpty()) {
            root.remove(K_MORPH);
            MorphState.MORPHS.remove(player.getUUID());
        } else {
            root.putString(K_MORPH, id);
            MorphState.MORPHS.put(player.getUUID(), id);
            applyEffects(player, id, root);
        }
        data.put(KEY, root);

        player.refreshDimensions();
        if (player.isAlive()) {
            if (adjustHealth) {
                player.setHealth(Math.max(1.0F, player.getMaxHealth() * ratio));
            } else {
                player.setHealth(player.getMaxHealth());
            }
        }

        Network.sendToAll(new SyncMorphPacket(player.getUUID(), id));

        ServerLevel level = (ServerLevel) player.level();
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + player.getBbHeight() * 0.5D,
                player.getZ(), 30, 0.4D, player.getBbHeight() * 0.4D, 0.4D, 0.08D);
        level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    private static UUID modUuid(Attribute attribute) {
        return UUID.nameUUIDFromBytes(("mobabsorb:" + attribute.getDescriptionId()).getBytes(StandardCharsets.UTF_8));
    }

    private static void clearEffects(ServerPlayer player, CompoundTag root) {
        for (Attribute attribute : ATTRS) {
            AttributeInstance mine = player.getAttribute(attribute);
            if (mine != null) {
                mine.removeModifier(modUuid(attribute));
            }
        }
        if (root.getBoolean(K_FLY)) {
            if (!player.isCreative() && !player.isSpectator()) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
            root.remove(K_FLY);
        }
        if (root.getBoolean(K_WATER)) {
            player.removeEffect(MobEffects.WATER_BREATHING);
            root.remove(K_WATER);
        }
        if (root.getBoolean(K_FIRE)) {
            player.removeEffect(MobEffects.FIRE_RESISTANCE);
            root.remove(K_FIRE);
        }
    }

    private static void applyEffects(ServerPlayer player, String id, CompoundTag root) {
        Optional<EntityType<?>> type = EntityType.byString(id);
        if (type.isEmpty()) {
            return;
        }
        Entity created = type.get().create(player.level());
        if (!(created instanceof LivingEntity mob)) {
            if (created != null) {
                created.discard();
            }
            return;
        }

        for (Attribute attribute : ATTRS) {
            AttributeInstance mine = player.getAttribute(attribute);
            if (mine == null || !mob.getAttributes().hasAttribute(attribute)) {
                continue;
            }
            double mobValue = mob.getAttributeValue(attribute);
            double amount;
            AttributeModifier.Operation op = AttributeModifier.Operation.ADDITION;

            if (attribute == Attributes.MOVEMENT_SPEED) {
                // 0.25 у моба примерно равно обычной скорости игрока
                double factor = Mth.clamp(mobValue / 0.25D, 0.4D, 2.5D);
                amount = factor - 1.0D;
                op = AttributeModifier.Operation.MULTIPLY_TOTAL;
            } else if (attribute == Attributes.MAX_HEALTH) {
                amount = Math.max(1.0D, mobValue) - mine.getBaseValue();
            } else if (attribute == Attributes.ATTACK_DAMAGE) {
                amount = mobValue - mine.getBaseValue();
            } else {
                amount = mobValue;
            }

            mine.removeModifier(modUuid(attribute));
            mine.addTransientModifier(new AttributeModifier(modUuid(attribute), "mobabsorb", amount, op));
        }

        if (canFly(mob)) {
            player.getAbilities().mayfly = true;
            player.onUpdateAbilities();
            root.putBoolean(K_FLY, true);
        }
        if (isAquatic(mob)) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,
                    MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
            root.putBoolean(K_WATER, true);
        }
        if (mob.fireImmune()) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,
                    MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
            root.putBoolean(K_FIRE, true);
        }

        mob.discard();
    }

    private static boolean canFly(LivingEntity mob) {
        if (mob instanceof FlyingAnimal || mob instanceof FlyingMob || mob instanceof Bat
                || mob instanceof Allay || mob instanceof Vex || mob instanceof Blaze) {
            return true;
        }
        return mob instanceof Mob m && m.getNavigation() instanceof FlyingPathNavigation;
    }

    private static boolean isAquatic(LivingEntity mob) {
        return mob instanceof WaterAnimal || mob instanceof Guardian || mob instanceof Axolotl;
    }

    // ------------------------------------------------------- синхронизация

    private static void syncAll(ServerPlayer player) {
        Network.sendToPlayer(new SyncAbsorbedPacket(getAbsorbed(player)), player);
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            String id = MorphState.MORPHS.get(other.getUUID());
            if (id != null) {
                Network.sendToPlayer(new SyncMorphPacket(other.getUUID(), id), player);
            }
        }
    }

    // ------------------------------------------------------------- события

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String morph = player.getPersistentData().getCompound(KEY).getString(K_MORPH);
        if (!morph.isEmpty()) {
            setMorph(player, morph, false);
        }
        syncAll(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        cancel(player);
        MorphState.MORPHS.remove(player.getUUID());
        Network.sendToAll(new SyncMorphPacket(player.getUUID(), ""));
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        CompoundTag old = event.getOriginal().getPersistentData().getCompound(KEY);
        event.getEntity().getPersistentData().put(KEY, old.copy());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String morph = player.getPersistentData().getCompound(KEY).getString(K_MORPH);
        if (!morph.isEmpty()) {
            setMorph(player, morph, false);
        }
        syncAll(player);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        player.refreshDimensions();
        syncAll(player);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }

        // Игрок отпустил C: моб оживает
        Progress p = PROGRESS.get(player.getUUID());
        if (p != null && player.level().getGameTime() - p.lastTick > 3) {
            cancel(player);
        }

        // Читы выключили: превращение снимается
        if (player.tickCount % 20 == 0 && MorphState.MORPHS.containsKey(player.getUUID()) && !cheats(player)) {
            setMorph(player, "", true);
            say(player, "Читы выключены: превращение снято");
        }
    }
}
