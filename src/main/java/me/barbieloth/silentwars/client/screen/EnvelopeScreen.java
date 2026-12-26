package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.document.EnvelopeState;
import me.barbieloth.silentwars.menu.EnvelopeMenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class EnvelopeScreen
        extends AbstractContainerScreen<EnvelopeMenu> {

    private static final Identifier OPEN_TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/gui_envelope.png"
            );

    private static final Identifier CLOSED_TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/gui_envelope_closed.png"
            );

    private Button closeButton;

    public EnvelopeScreen(
            EnvelopeMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title, 176, 240);

        this.titleLabelX = 8;
        this.titleLabelY = 55;

        this.inventoryLabelX = 8;
        this.inventoryLabelY = 130;
    }

    @Override
    protected void init() {

        super.init();

        closeButton = null;

        if (menu.getState() == EnvelopeState.EMPTY) {

            closeButton = addRenderableWidget(
                    Button.builder(
                                    Component.translatable(
                                            "button.silentwars.envelope_close"
                                    ),
                                    button -> sendButton(EnvelopeMenu.BUTTON_CLOSE)
                            )
                            .bounds(
                                    leftPos + 28,
                                    topPos + 103,
                                    120,
                                    20
                            )
                            .build()
            );

            updateCloseButton();
        }

        if (menu.getState() == EnvelopeState.CLOSED
                || menu.getState() == EnvelopeState.SEALED) {

            addRenderableWidget(
                    Button.builder(
                                    Component.translatable(
                                            "button.silentwars.envelope_open"
                                    ),
                                    button -> sendButton(EnvelopeMenu.BUTTON_OPEN)
                            )
                            .bounds(
                                    leftPos + 28,
                                    topPos + 103,
                                    120,
                                    20
                            )
                            .build()
            );
        }
    }

    private void sendButton(int id) {

        if (Minecraft.getInstance().gameMode != null) {

            Minecraft.getInstance().gameMode
                    .handleInventoryButtonClick(
                            menu.containerId,
                            id
                    );
        }
    }

    private void updateCloseButton() {

        if (closeButton != null) {

            closeButton.visible = menu.hasDocuments();

            closeButton.active =
                    menu.hasDocuments()
                            && menu.getCarried().isEmpty();
        }
    }

    @Override
    protected void containerTick() {

        super.containerTick();

        updateCloseButton();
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

        Identifier texture = menu.areDocumentsVisible()
                ? OPEN_TEXTURE
                : CLOSED_TEXTURE;

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texture,
                leftPos,
                topPos,
                40,
                8,
                imageWidth,
                imageHeight,
                256,
                256
        );

        drawPlayerInventory(graphics);
    }

    private void drawPlayerInventory(
            GuiGraphicsExtractor graphics
    ) {

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {

                drawSlot(
                        graphics,
                        8 + col * 18,
                        144 + row * 18,
                        false
                );
            }
        }

        for (int i = 0; i < 9; i++) {

            drawSlot(
                    graphics,
                    8 + i * 18,
                    202,
                    menu.isLockedSlot(i)
            );
        }
    }

    private void drawSlot(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            boolean locked
    ) {

        int px = leftPos + x;
        int py = topPos + y;

        graphics.fill(
                px - 1,
                py - 1,
                px + 17,
                py + 17,
                0xFF6B5C3E
        );

        graphics.fill(
                px,
                py,
                px + 16,
                py + 16,
                locked ? 0xFF9C6651 : 0xFFB4A570
        );
    }
}