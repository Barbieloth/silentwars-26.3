package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import me.barbieloth.silentwars.momo.hardware.MomoPart;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class MomoServiceScreen
        extends AbstractContainerScreen<MomoServiceMenu> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/momo_service.png"
            );

    private final Button[] panels = new Button[6];

    private Button wake;

    public MomoServiceScreen(
            MomoServiceMenu menu,
            Inventory inventory,
            Component title
    ) {

        super(
                menu,
                inventory,
                title,
                230,
                216
        );
    }

    @Override
    protected void init() {

        super.init();

        for (int i = 0; i < panels.length; i++) {

            int index = i;

            panels[i] = addRenderableWidget(
                    Button.builder(
                            Component.empty(),
                            button -> send(index)
                    ).bounds(
                            leftPos + 12 + (i % 2) * 108,
                            topPos + 35 + (i / 2) * 20,
                            98,
                            18
                    ).build()
            );
        }

        wake = addRenderableWidget(
                Button.builder(
                        Component.translatable(
                                "button.silentwars.momo_wake"
                        ),
                        button -> send(
                                MomoServiceMenu.WAKE_BUTTON
                        )
                ).bounds(
                        leftPos + 175,
                        topPos + 96,
                        43,
                        18
                ).build()
        );

        refresh();
    }

    private void send(int id) {

        Minecraft minecraft =
                Minecraft.getInstance();

        if (minecraft.gameMode != null) {

            minecraft.gameMode.handleInventoryButtonClick(
                    menu.containerId,
                    id
            );
        }
    }

    private void refresh() {

        for (int i = 0; i < panels.length; i++) {

            boolean open = menu.isPanelOpen(i);

            panels[i].setMessage(
                    Component.literal(open ? "- " : "+ ")
                            .append(
                                    Component.translatable(
                                            MomoPart.values()[i]
                                                    .translationKey()
                                    )
                            )
            );
        }

        wake.active = menu.canWake();
    }

    @Override
    protected void containerTick() {

        super.containerTick();

        refresh();
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                leftPos,
                topPos,
                0,
                0,
                230,
                216,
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
                12,
                8,
                0xFFE5F0F5,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.momo_energy",
                        menu.getEnergyPercent()
                ),
                12,
                22,
                0xFF7FE1AD,
                false
        );

        graphics.fill(
                130,
                22,
                218,
                29,
                0xFF17242C
        );

        graphics.fill(
                130,
                22,
                130 + menu.getEnergyPercent() * 88 / 100,
                29,
                0xFF4FCB92
        );
    }
}