package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.menu.MomoRemoteMenu;
import me.barbieloth.silentwars.momo.MomoWork;
import me.barbieloth.silentwars.momo.behavior.MomoMode;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.momo.hardware.MomoWear;
import me.barbieloth.silentwars.signal.Frequency;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class MomoRemoteScreen extends AbstractContainerScreen<MomoRemoteMenu> {

    private static final int TEXT = 0xFFFFEAF3;
    private static final int GREEN = 0xFF78E6BC;
    private static final int MUTED = 0xFFC7ABB9;
    private static final int WARN = 0xFFFFBB67;
    private static final int RED = 0xFFFF858C;
    private static final String LABEL = "label.silentwars.remote_";
    private final Button[] modes = new Button[MomoMode.values().length];
    private final Button[] tasks = new Button[4];

    public MomoRemoteScreen(MomoRemoteMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 306, 222);
    }

    @Override
    protected void init() {
        super.init();
        for (MomoMode mode : MomoMode.values()) {
            int id = mode.id();
            modes[id] = button(MomoRemoteMenu.MODE + id, 9 + 145 * (id % 2),
                    128 + 19 * (id / 2), Component.translatable(mode.translationKey()),
                    Component.translatable(mode.descriptionKey()));
        }
        task(MomoWork.IDLE, 154, 166, "cancel");
        task(MomoWork.DELIVER, 9, 185, "deliver");
        task(MomoWork.FETCH, 154, 185, "fetch");
        task(MomoWork.RETURN, 9, 204, "return");
        updateButtons();
    }

    private void task(int action, int x, int y, String name) {
        tasks[action] = button(action, x, y, Component.translatable("button.silentwars.work_" + name),
                Component.translatable("tooltip.silentwars.work_" + name));
    }

    private Button button(int id, int x, int y, Component label, Component tip) {
        return addRenderableWidget(Button.builder(label, button -> {
            var gameMode = Minecraft.getInstance().gameMode;
            if (gameMode != null) {
                gameMode.handleInventoryButtonClick(menu.containerId, id);
            }
        }).bounds(leftPos + x, topPos + y, 143, 16).tooltip(Tooltip.create(tip)).build());
    }

    private void updateButtons() {
        boolean ready = menu.state() == MomoRemoteMenu.READY && menu.signal() > 0;
        boolean idle = menu.task() == MomoWork.IDLE;
        for (var mode : MomoMode.values()) {
            modes[mode.id()].active = ready && idle && menu.mode() != mode
                    && (mode != MomoMode.RETURN_HOME || menu.homeAvailable());
        }
        tasks[MomoWork.IDLE].active = ready && !idle;
        tasks[MomoWork.RETURN].active = ready && idle && menu.occupied() > 0;
        tasks[MomoWork.FETCH].active = ready && idle && menu.marked() && menu.occupied() == 0;
        tasks[MomoWork.DELIVER].active = ready && idle && menu.marked() && menu.occupied() > 0;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF86536C);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF211825);
        g.fill(x + 5, y + 5, x + 301, y + 21, 0xFF442A41);
        g.fill(x + 8, y + 25, x + 151, y + 124, 0xFF15121C);
        g.fill(x + 154, y + 25, x + 298, y + 124, 0xFF15121C);
    }

    private void text(GuiGraphicsExtractor g, Component value, int x, int y, int width, int color) {
        g.text(font, font.plainSubstrByWidth(value.getString(), width), x, y, color, false);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        text(g, title, 10, 9, 111, TEXT);
        if (menu.signal() <= 0) {
            text(g, Component.translatable(LABEL + "offline"), 12, 33, 136, RED);
            text(g, Component.translatable(LABEL + "waiting"), 159, 33, 134, MUTED);
            return;
        }
        text(g, Component.translatable(LABEL + (menu.relayed() ? "relay" : "direct"),
                Frequency.format(menu.frequency()), menu.signal()), 122, 9, 175, GREEN);
        text(g, Component.translatable(LABEL + "state_" + menu.state()), 13, 30, 134,
                menu.state() == MomoRemoteMenu.READY ? GREEN : WARN);
        text(g, Component.literal(menu.position().toShortString()), 13, 43, 134, TEXT);
        text(g, Component.translatable("label.silentwars.momo_energy", menu.charge()), 13, 56, 134,
                menu.charge() < 15 ? RED : TEXT);
        text(g, Component.translatable("label.silentwars.momo_body", menu.body()), 13, 69, 134,
                menu.body() < 50 ? RED : TEXT);
        text(g, Component.translatable(menu.mode().translationKey()), 13, 82, 134, MUTED);
        text(g, Component.translatable(LABEL + "cargo", menu.occupied(), MomoWork.SIZE),
                13, 95, 134, MUTED);
        text(g, Component.translatable(menu.task() == MomoWork.IDLE ? LABEL + "idle"
                : "label.silentwars.work_task_" + menu.task()), 13, 108, 134, GREEN);

        text(g, Component.translatable(LABEL + "wear"), 159, 30, 134, MUTED);
        for (MomoPart part : MomoPart.values()) {
            int i = part.ordinal();
            int tier = menu.tier(i);
            int wear = menu.wear(i);
            int color = tier == 0 || wear >= MomoWear.MAX ? RED : wear >= MomoWear.CRITICAL ? WARN : GREEN;
            int y = 43 + i * 13;
            text(g, Component.translatable(part.translationKey()), 159, y, 64, TEXT);
            if (tier == 0) {
                text(g, Component.translatable(LABEL + "missing"), 226, y, 68, RED);
            } else {
                text(g, Component.literal(MomoGeneration.values()[tier - 1].label), 226, y, 37, MUTED);
                String value = (wear / 100) + "%";
                g.text(font, value, 293 - font.width(value), y, color, false);
            }
        }
        String status = menu.result() > 0 ? "accepted" : menu.result() < 0 ? "rejected"
                : menu.marked() ? "marked" : "unmarked";
        text(g, Component.translatable(LABEL + status), 159, 208, 138, menu.result() < 0 ? RED : MUTED);
    }
}
