package com.mobabsorb.client;

import com.mobabsorb.MobAbsorb;
import com.mobabsorb.MorphState;
import com.mobabsorb.network.AbsorbHoldPacket;
import com.mobabsorb.network.Network;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;

@Mod.EventBusSubscriber(modid = MobAbsorb.MODID, value = Dist.CLIENT)
public final class ClientHandler {

    public static final KeyMapping ABSORB_KEY = new KeyMapping(
            "key.mobabsorb.absorb", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.mobabsorb");

    public static final KeyMapping MENU_KEY = new KeyMapping(
            "key.mobabsorb.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, "key.categories.mobabsorb");

    private static int holdTicks;
    private static int refreshTimer;

    private ClientHandler() {
    }

    private static void say(LocalPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            holdTicks = 0;
            return;
        }

        MorphRenderer.tick(mc);

        // От 3 лица, пока ты в облике моба
        if (MorphState.MORPHS.containsKey(player.getUUID()) && mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }

        // Раз в секунду пересчитываем хитбоксы превращённых игроков (на случай, если пакет пришёл рано)
        if (++refreshTimer >= 20) {
            refreshTimer = 0;
            for (Player other : mc.level.players()) {
                if (MorphState.MORPHS.containsKey(other.getUUID())) {
                    other.refreshDimensions();
                }
            }
        }

        // F7: меню
        while (MENU_KEY.consumeClick()) {
            if (mc.screen != null) {
                continue;
            }
            if (!player.hasPermissions(MobAbsorb.PERMISSION_LEVEL)) {
                say(player, "Читы выключены: меню недоступно");
            } else {
                mc.setScreen(new MorphScreen());
            }
        }

        // C: зажать на мобе
        boolean cheats = player.hasPermissions(MobAbsorb.PERMISSION_LEVEL);
        while (ABSORB_KEY.consumeClick()) {
            if (!cheats && mc.screen == null) {
                say(player, "Читы выключены: поглощение недоступно");
            }
        }

        boolean holding = ABSORB_KEY.isDown() && cheats && mc.screen == null;
        Mob target = null;
        if (holding && mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Mob mob
                && mob.isAlive() && mob.getType() != EntityType.ENDER_DRAGON
                && player.distanceTo(mob) <= 6.0F) {
            target = mob;
        }

        if (target != null) {
            Network.sendToServer(new AbsorbHoldPacket(target.getId()));
            holdTicks = Math.min(holdTicks + 1, MobAbsorb.ABSORB_TICKS);
        } else {
            holdTicks = 0;
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (holdTicks <= 0) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        int w = 80;
        int x = g.guiWidth() / 2 - w / 2;
        int y = g.guiHeight() / 2 + 22;
        float fraction = Math.min(1.0F, holdTicks / (float) MobAbsorb.ABSORB_TICKS);
        g.fill(x - 1, y - 1, x + w + 1, y + 5, 0xFF000000);
        g.fill(x, y, x + (int) (w * fraction), y + 4, 0xFF9B30FF);
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        MorphRenderer.render(event);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        holdTicks = 0;
        MorphState.MORPHS.clear();
        MorphRenderer.clear();
        ClientState.absorbed = new ArrayList<>();
    }
}
