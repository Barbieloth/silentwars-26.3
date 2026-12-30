package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.menu.MomoCargoMenu;
import me.barbieloth.silentwars.momo.MomoWork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class MomoCargoScreen extends AbstractContainerScreen<MomoCargoMenu> {

    private static final int TEXT = 0xFFFFEAF3;
    private static final int MINT = 0xFF88DD99;
    private final Button[] actions = new Button[4];

    public MomoCargoScreen(MomoCargoMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 202, 212);
    }

    @Override
    protected void init() {
        super.init();
        action(MomoWork.DELIVER, 9, 67, "deliver");
        action(MomoWork.FETCH, 103, 67, "fetch");
        action(MomoWork.RETURN, 9, 88, "return");
        action(MomoWork.IDLE, 103, 88, "cancel");
        updateActions();
    }

    private void action(int id, int x, int y, String name) {
        actions[id] = addRenderableWidget(Button.builder(
                Component.translatable("button.silentwars.work_" + name), button -> {
                    var client = Minecraft.getInstance();
                    if (client.gameMode != null) {
                        client.gameMode.handleInventoryButtonClick(menu.containerId, id);
                    }
                }).bounds(leftPos + x, topPos + y, 90, 19)
                .tooltip(Tooltip.create(Component.translatable("tooltip.silentwars.work_" + name)))
                .build());
    }

    private void updateActions() {
        boolean idle = menu.task() == MomoWork.IDLE;
        boolean loaded = false;
        for (int i = 0; i < MomoWork.SIZE; i++) {
            loaded |= menu.getSlot(i).hasItem();
        }
        actions[MomoWork.IDLE].active = !idle;
        actions[MomoWork.DELIVER].active = idle && loaded && menu.target() != null;
        actions[MomoWork.FETCH].active = idle && !loaded && menu.target() != null;
        actions[MomoWork.RETURN].active = idle && loaded;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateActions();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF86536C);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF211825);
        graphics.fill(x + 5, y + 5, x + imageWidth - 5, y + 21, 0xFF442A41);
        for (var slot : menu.slots) {
            int sx = x + slot.x;
            int sy = y + slot.y;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17,
                    slot.y == MomoCargoMenu.CARGO_Y ? 0xFF508575 : 0xFF624259);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF15121C);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, 10, 9, TEXT, false);
        var mark = menu.target();
        var destination = mark == null ? Component.translatable("label.silentwars.work_no_target")
                : Component.translatable("label.silentwars.work_target", mark.pos().toShortString());
        graphics.text(font, font.plainSubstrByWidth(destination.getString(), imageWidth - 18),
                10, 24, TEXT, false);
        graphics.text(font, Component.translatable("label.silentwars.work_task_" + menu.task()),
                10, 35, MINT, false);
        var hint = Component.translatable(menu.failed()
                ? "label.silentwars.work_error" : "tooltip.silentwars.work_mark");
        graphics.text(font, hint, 10, 114, menu.failed() ? 0xFFFF8888 : 0xFFDAB3C8, false);
    }
}
