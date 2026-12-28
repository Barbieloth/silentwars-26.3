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
    private static final Identifier INVENTORY_TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/momo_activation_inventory.png"
            );
    private EditBox nameBox;
    private Button activateButton;

    public MomoActivationScreen(
            MomoActivationMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title, 220, 244);
    }

    @Override
    protected void init() {
        super.init();

        String previousName = menu.isRegistered()
                ? menu.getStoredName()
                : nameBox == null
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
        nameBox.setEditable(!menu.isRegistered());
        addRenderableWidget(nameBox);

        activateButton = addRenderableWidget(
                Button.builder(
                        Component.translatable(
                                menu.isRegistered()
                                        ? "button.silentwars.momo_reactivate"
                                        : "button.silentwars.momo_activate"
                        ),
                        button -> activate()
                ).bounds(
                leftPos + 87,
                topPos + 132,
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
                (menu.isRegistered()
                        || MomoActivationMenu.validName(
                        nameBox.getValue().strip()
                ))
                        && menu.hasAcceptedKey()
                        && menu.getCarried().isEmpty();
    }

    private void activate() {

        String name = nameBox.getValue().strip();

        if ((!menu.isRegistered()
                && !MomoActivationMenu.validName(name))
                || !menu.hasAcceptedKey()
                || !menu.getCarried().isEmpty()) {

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
                220,
                126,
                220,
                126
        );

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                INVENTORY_TEXTURE,
                leftPos,
                topPos + 126,
                0,
                0,
                220,
                118,
                220,
                118
        );

        graphics.fill(
                leftPos + 183,
                topPos + 85,
                leftPos + 201,
                topPos + 103,
                0xFFAD7397
        );

        graphics.fill(
                leftPos + 184,
                topPos + 86,
                leftPos + 200,
                topPos + 102,
                0xFF15121D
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

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.momo_key"
                ),
                90,
                90,
                0xFFFFD6E9,
                false
        );

        graphics.text(
                font,
                playerInventoryTitle,
                29,
                152,
                0xFFFFD6E9,
                false
        );
    }
    @Override
    protected void containerTick() {

        super.containerTick();

        updateButton();
    }
}