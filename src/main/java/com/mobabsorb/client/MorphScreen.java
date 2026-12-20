package com.mobabsorb.client;

import com.mobabsorb.MorphState;
import com.mobabsorb.network.MorphRequestPacket;
import com.mobabsorb.network.Network;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Optional;

/** Меню по F7: список поглощённых мобов, по клику превращаешься. */
public class MorphScreen extends Screen {

    private static final int COLS = 3;
    private static final int BUTTON_W = 124;
    private static final int BUTTON_H = 20;
    private static final int GAP = 4;
    private static final int GRID_TOP = 58;

    private int page;

    public MorphScreen() {
        super(Component.literal("Поглощённые мобы"));
    }

    private int rows() {
        return Math.max(1, (this.height - GRID_TOP - 44) / (BUTTON_H + GAP));
    }

    private static Component nameOf(String id) {
        Optional<EntityType<?>> type = EntityType.byString(id);
        if (type.isPresent()) {
            return type.get().getDescription();
        }
        return Component.literal(id);
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        String current = mc.player == null ? null : MorphState.MORPHS.get(mc.player.getUUID());

        this.addRenderableWidget(Button.builder(
                        Component.literal("Стать человеком"),
                        b -> choose(""))
                .bounds(this.width / 2 - 80, 30, 160, BUTTON_H)
                .build());

        List<String> list = ClientState.absorbed;
        int perPage = COLS * rows();
        int pages = Math.max(1, (list.size() + perPage - 1) / perPage);
        if (page >= pages) {
            page = pages - 1;
        }

        int gridW = COLS * BUTTON_W + (COLS - 1) * GAP;
        int startX = this.width / 2 - gridW / 2;
        int from = page * perPage;
        int to = Math.min(list.size(), from + perPage);

        for (int i = from; i < to; i++) {
            String id = list.get(i);
            int slot = i - from;
            int x = startX + (slot % COLS) * (BUTTON_W + GAP);
            int y = GRID_TOP + (slot / COLS) * (BUTTON_H + GAP);

            Component label = nameOf(id);
            if (id.equals(current)) {
                label = label.copy().withStyle(ChatFormatting.GREEN);
            }
            this.addRenderableWidget(Button.builder(label, b -> choose(id))
                    .bounds(x, y, BUTTON_W, BUTTON_H)
                    .build());
        }

        int navY = this.height - 28;
        Button prev = Button.builder(Component.literal("<"), b -> {
            page--;
            this.rebuildWidgets();
        }).bounds(this.width / 2 - 110, navY, 40, BUTTON_H).build();
        prev.active = page > 0;
        this.addRenderableWidget(prev);

        this.addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> this.onClose())
                .bounds(this.width / 2 - 50, navY, 100, BUTTON_H)
                .build());

        Button next = Button.builder(Component.literal(">"), b -> {
            page++;
            this.rebuildWidgets();
        }).bounds(this.width / 2 + 70, navY, 40, BUTTON_H).build();
        next.active = page < pages - 1;
        this.addRenderableWidget(next);
    }

    private void choose(String id) {
        Network.sendToServer(new MorphRequestPacket(id));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xB0000000);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
        if (ClientState.absorbed.isEmpty()) {
            graphics.drawCenteredString(this.font,
                    Component.literal("Пока никого нет. Зажми C на мобе, чтобы поглотить его."),
                    this.width / 2, this.height / 2, 0xAAAAAA);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ClientHandler.MENU_KEY.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
