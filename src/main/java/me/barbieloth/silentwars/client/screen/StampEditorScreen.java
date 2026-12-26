package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.menu.StampEditorMenu;
import me.barbieloth.silentwars.network.SaveStampPayload;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Arrays;

public class StampEditorScreen
        extends AbstractContainerScreen<StampEditorMenu> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/gui_stamp_editor.png"
            );

    private static final int GRID_X = 16;
    private static final int GRID_Y = 16;
    private static final int CELL_SIZE = 9;

    private final boolean[] pixels;

    private Button saveButton;

    private boolean drawing = false;

    public StampEditorScreen(
            StampEditorMenu menu,
            Inventory inventory,
            Component title
    ) {

        super(menu, inventory, title, 178, 204);

        pixels = StampPattern.decode(
                menu.getInitialPattern()
        );
    }

    @Override
    protected void init() {

        super.init();

        addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "button.silentwars.stamp_clear"
                                ),
                                button -> clear()
                        )
                        .bounds(
                                leftPos + 8,
                                topPos + 181,
                                79,
                                20
                        )
                        .build()
        );

        saveButton = addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "button.silentwars.stamp_save"
                                ),
                                button -> save()
                        )
                        .bounds(
                                leftPos + 91,
                                topPos + 181,
                                79,
                                20
                        )
                        .build()
        );

        updateSaveButton();
    }

    private void clear() {

        Arrays.fill(pixels, false);

        updateSaveButton();
    }

    private void save() {

        String pattern = StampPattern.encode(pixels);

        if (StampPattern.isEmpty(pattern)) {
            return;
        }

        ClientPacketDistributor.sendToServer(
                new SaveStampPayload(
                        menu.containerId,
                        pattern
                )
        );
    }

    private void updateSaveButton() {

        if (saveButton != null) {

            saveButton.active = !StampPattern.isEmpty(
                    StampPattern.encode(pixels)
            );
        }
    }

    private boolean paint(
            double mouseX,
            double mouseY,
            int button
    ) {

        double relativeX = mouseX - leftPos - GRID_X;
        double relativeY = mouseY - topPos - GRID_Y;

        int gridSize = StampPattern.SIZE * CELL_SIZE;

        if (relativeX < 0
                || relativeY < 0
                || relativeX >= gridSize
                || relativeY >= gridSize) {

            return false;
        }

        if (button != InputConstants.MOUSE_BUTTON_LEFT
                && button != InputConstants.MOUSE_BUTTON_RIGHT) {

            return false;
        }

        int x = (int) relativeX / CELL_SIZE;
        int y = (int) relativeY / CELL_SIZE;

        pixels[y * StampPattern.SIZE + x] =
                button == InputConstants.MOUSE_BUTTON_LEFT;

        updateSaveButton();

        return true;
    }

    @Override
    public boolean mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick
    ) {

        if (paint(event.x(), event.y(), event.button())) {

            drawing = true;

            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(
            MouseButtonEvent event,
            double dragX,
            double dragY
    ) {

        if (drawing) {

            int steps = Math.max(
                    1,
                    (int) Math.ceil(
                            Math.hypot(dragX, dragY) / 4.0
                    )
            );

            for (int i = 0; i <= steps; i++) {

                double t = (double) i / steps;

                double x = event.x() - dragX + dragX * t;
                double y = event.y() - dragY + dragY * t;

                paint(x, y, event.button());
            }

            return true;
        }

        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {

        if (drawing) {

            drawing = false;

            return true;
        }

        return super.mouseReleased(event);
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {

        super.extractBackground(
                graphics,
                mouseX,
                mouseY,
                partialTick
        );

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                leftPos,
                topPos,
                39,
                40,
                178,
                178,
                256,
                256
        );

        graphics.fill(
                leftPos,
                topPos + 178,
                leftPos + 178,
                topPos + 204,
                0xFFEDBF96
        );

    }

    private void drawPixels(GuiGraphicsExtractor graphics) {

        for (int y = 0; y < StampPattern.SIZE; y++) {
            for (int x = 0; x < StampPattern.SIZE; x++) {

                int px = GRID_X + x * CELL_SIZE + 1;
                int py = GRID_Y + y * CELL_SIZE + 1;

                int color = pixels[y * StampPattern.SIZE + x]
                        ? 0xFF352016
                        : 0xFF945D40;

                graphics.fill(
                        px,
                        py,
                        px + 8,
                        py + 8,
                        color
                );
            }
        }
    }

    @Override
    protected void extractLabels(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {
        drawPixels(graphics);

        graphics.text(
                font,
                title,
                8,
                5,
                0xFF403020,
                false
        );
    }
}