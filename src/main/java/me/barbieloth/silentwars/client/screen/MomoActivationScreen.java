package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.MomoActivationMenu;
import me.barbieloth.silentwars.network.MomoActivatePayload;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class MomoActivationScreen
        extends AbstractContainerScreen<MomoActivationMenu> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/momo_activation.png"
            );

    private EditBox nameBox;
    private Button activateButton;

    public MomoActivationScreen(
            MomoActivationMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title, 220, 126);
    }

    @Override
    protected void init() {
        super.init();

        String previousName = nameBox == null
                ? ""
                : nameBox.getValue();

        nameBox = new EditBox(
                font,
                leftPos + 87,
                topPos + 53,
                122,
                20,
                Component.translatable(
                        "label.silentwars.momo_name"
                )
        );

        nameBox.setMaxLength(
                MomoActivationMenu.MAX_NAME_LENGTH
        );

        nameBox.setValue(previousName);

        addRenderableWidget(nameBox);

        activateButton = addRenderableWidget(
                Button.builder(
                        Component.translatable(
                                "button.silentwars.momo_activate"
                        ),
                        button -> activate()
                ).bounds(
                        leftPos + 87,
                        topPos + 84,
                        122,
                        20
                ).build()
        );

        nameBox.setResponder(value -> updateButton());

        updateButton();

        setInitialFocus(nameBox);
    }

    private void updateButton() {
        activateButton.active =
                MomoActivationMenu.validName(
                        nameBox.getValue().strip()
                );
    }

    private void activate() {
        String name = nameBox.getValue().strip();

        if (!MomoActivationMenu.validName(name)) {
            return;
        }

        ClientPacketDistributor.sendToServer(
                new MomoActivatePayload(
                        menu.containerId,
                        name
                )
        );
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!event.isEscape()
                && !event.isCycleFocus()
                && nameBox.canConsumeInput()) {

            nameBox.keyPressed(event);
            return true;
        }

        return super.keyPressed(event);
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
                0,
                0,
                imageWidth,
                imageHeight,
                220,
                126
        );
    }

    @Override
    protected void extractLabels(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {
        graphics.text(
                font,
                title,
                29,
                11,
                0xFFFFEAF3,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.momo_name"
                ),
                87,
                40,
                0xFFFFD6E9,
                false
        );
    }
}