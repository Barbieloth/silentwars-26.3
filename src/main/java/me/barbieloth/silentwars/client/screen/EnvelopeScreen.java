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
import com.mojang.blaze3d.platform.InputConstants;
import me.barbieloth.silentwars.client.renderer.StampPatternRenderer;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.InputConstants;

import me.barbieloth.silentwars.document.EnvelopeImprintGeometry;
import me.barbieloth.silentwars.items.StampItem;
import me.barbieloth.silentwars.network.ApplyStampPayload;
import me.barbieloth.silentwars.document.EnvelopeSeal;
import me.barbieloth.silentwars.document.EnvelopeSealGeometry;
import me.barbieloth.silentwars.items.SealItem;
import me.barbieloth.silentwars.network.ApplySealPayload;

import java.util.List;
import net.minecraft.client.input.MouseButtonEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
public class EnvelopeScreen
        extends AbstractContainerScreen<EnvelopeMenu> {
    private static final int IMPRINT_COLOR = 0xFF963A35;
    private static final int PREVIEW_COLOR = 0x88963A35;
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
    private Button openButton;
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
        openButton = null;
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

            openButton = addRenderableWidget(
                    Button.builder(
                                    getOpenButtonText(),
                                    button -> sendButton(
                                            EnvelopeMenu.BUTTON_OPEN
                                    )
                            )
                            .bounds(
                                    leftPos + 100,
                                    topPos + 123,
                                    68,
                                    16
                            )
                            .build()
            );

            updateOpenButton();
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

        updateOpenButton();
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

        drawImprint(graphics, mouseX, mouseY);

        drawSeal(graphics, mouseX, mouseY);

        drawSealTooltip(graphics, mouseX, mouseY);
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
                0xFF41555B
        );

        graphics.fill(
                px,
                py,
                px + 16,
                py + 16,
                locked ? 0xFFAD5B49 : 0xFF94A7AA
        );
    }

    @Override
    public boolean mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick
    ) {

        int x = (int) Math.floor(
                event.x() - leftPos
        );

        int y = (int) Math.floor(
                event.y() - topPos
        );

        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {

            if (menu.canApplyStamp()
                    && EnvelopeImprintGeometry.canPlace(x, y)) {

                ClientPacketDistributor.sendToServer(
                        new ApplyStampPayload(
                                menu.containerId,
                                x,
                                y
                        )
                );

                return true;
            }

            if (menu.canPlaceSeal(x, y)) {

                ClientPacketDistributor.sendToServer(
                        new ApplySealPayload(
                                menu.containerId,
                                x,
                                y
                        )
                );

                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }
    @Override
    protected void extractLabels(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {
    }
    private void drawImprint(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {

        if (menu.hasImprint()) {

            EnvelopeImprintRenderer.draw(
                    graphics,
                    menu.getImprint(),
                    leftPos,
                    topPos,
                    menu.getImprintX(),
                    menu.getState() == EnvelopeState.OPENED,
                    IMPRINT_COLOR
            );

            return;
        }

        if (!menu.canApplyStamp()) {
            return;
        }

        int x = mouseX - leftPos;
        int y = mouseY - topPos;

        if (!EnvelopeImprintGeometry.canPlace(x, y)) {
            return;
        }

        EnvelopeImprintRenderer.draw(
                graphics,
                StampItem.getPattern(menu.getCarried()),
                leftPos,
                topPos,
                x,
                false,
                PREVIEW_COLOR
        );
    }
    private void drawSeal(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {

        EnvelopeSeal seal = menu.getSeal();

        if (seal != null) {

            EnvelopeSealRenderer.draw(
                    graphics,
                    font,
                    seal,
                    leftPos,
                    topPos,
                    menu.getState() == EnvelopeState.OPENED,
                    false
            );

            return;
        }

        int x = mouseX - leftPos;
        int y = mouseY - topPos;

        if (!menu.canPlaceSeal(x, y)) {
            return;
        }

        var stack = menu.getCarried();

        EnvelopeSeal preview = new EnvelopeSeal(
                SealItem.getBatchId(stack),
                SealItem.getSealName(stack),
                SealItem.getSealNumber(stack),
                x
        );

        EnvelopeSealRenderer.draw(
                graphics,
                font,
                preview,
                leftPos,
                topPos,
                false,
                true
        );
    }
    private void drawSealTooltip(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {

        EnvelopeSeal seal = menu.getSeal();

        if (seal == null || !menu.getCarried().isEmpty()) {
            return;
        }

        int x = mouseX - leftPos;
        int y = mouseY - topPos;

        if (!EnvelopeSealGeometry.contains(
                seal.x(),
                x,
                y
        )) {

            return;
        }

        boolean opened =
                menu.getState() == EnvelopeState.OPENED;

        if (opened
                && !EnvelopeImprintGeometry.isFrontPixel(x, y)) {

            return;
        }

        graphics.setComponentTooltipForNextFrame(
                font,
                List.of(
                        Component.literal(seal.name()),

                        Component.translatable(
                                "tooltip.silentwars.seal_number",
                                SealItem.formatNumber(seal.number())
                        ),

                        Component.translatable(
                                opened
                                        ? "tooltip.silentwars.envelope_seal_broken"
                                        : "tooltip.silentwars.envelope_seal_intact"
                        )
                ),
                mouseX,
                mouseY
        );
    }
    private Component getOpenButtonText() {

        return Component.translatable(
                menu.hasImprint()
                        || menu.hasSeal()
                        || menu.getState() == EnvelopeState.SEALED
                        ? "button.silentwars.envelope_open"
                        : "button.silentwars.envelope_reopen"
        );
    }

    private void updateOpenButton() {

        if (openButton != null) {

            openButton.setMessage(
                    getOpenButtonText()
            );

            openButton.active =
                    menu.getCarried().isEmpty();
        }
    }
}