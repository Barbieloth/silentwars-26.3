package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.document.SealBatch;
import me.barbieloth.silentwars.menu.SealPackEditorMenu;
import me.barbieloth.silentwars.network.SaveSealPackPayload;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import me.barbieloth.silentwars.SilentWars;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class SealPackEditorScreen
        extends AbstractContainerScreen<SealPackEditorMenu> {

    private EditBox nameBox;
    private Button saveButton;
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/gui_seal_pack_editor.png"
            );
    public SealPackEditorScreen(
            SealPackEditorMenu menu,
            Inventory inventory,
            Component title
    ) {

        super(menu, inventory, title, 220, 116);
    }

    @Override
    protected void init() {

        super.init();

        String previousName = nameBox == null
                ? ""
                : nameBox.getValue();

        nameBox = new EditBox(
                font,
                leftPos + 10,
                topPos + 36,
                200,
                20,
                Component.translatable(
                        "label.silentwars.seal_pack_name"
                )
        );

        nameBox.setMaxLength(
                SealBatch.MAX_NAME_LENGTH
        );

        nameBox.setValue(previousName);

        addRenderableWidget(nameBox);

        saveButton = addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "button.silentwars.seal_pack_register"
                                ),
                                button -> save()
                        )
                        .bounds(
                                leftPos + 10,
                                topPos + 86,
                                200,
                                20
                        )
                        .build()
        );

        nameBox.setResponder(value -> updateButton());

        updateButton();

        setInitialFocus(nameBox);
    }

    private void updateButton() {

        saveButton.active =
                SealBatch.isValidName(
                        nameBox.getValue().strip()
                );
    }

    private void save() {

        String name = nameBox.getValue().strip();

        if (!SealBatch.isValidName(name)) {
            return;
        }

        ClientPacketDistributor.sendToServer(
                new SaveSealPackPayload(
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
                18,
                70,
                220,
                116,
                256,
                256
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
                10,
                10,
                0xFF403020,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.seal_pack_name"
                ),
                10,
                25,
                0xFF403020,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.seal_pack_capacity",
                        SealBatch.CAPACITY
                ),
                10,
                62,
                0xFF403020,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.seal_pack_warning"
                ),
                10,
                74,
                0xFF963A35,
                false
        );
    }
}