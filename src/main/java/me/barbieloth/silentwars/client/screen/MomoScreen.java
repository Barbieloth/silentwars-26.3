package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.menu.MomoMenu;

import momo.motion.MomoDirector;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class MomoScreen
        extends AbstractContainerScreen<MomoMenu> {

    private static final MomoDirector.Clip[] CLIPS =
            MomoDirector.Clip.values();

    private static final int PAGE_SIZE = 8;

    private final Button[] animationButtons =
            new Button[PAGE_SIZE];

    private Button previousButton;
    private Button nextButton;

    private int page = 0;

    public MomoScreen(
            MomoMenu menu,
            Inventory inventory,
            Component title
    ) {

        super(menu, inventory, title, 310, 164);
    }

    @Override
    protected void init() {

        super.init();

        for (int i = 0; i < PAGE_SIZE; i++) {

            int index = i;

            int x = 8 + i % 2 * 149;
            int y = 32 + i / 2 * 23;

            animationButtons[i] = addRenderableWidget(

                    Button.builder(
                                    Component.empty(),
                                    button -> selectAnimation(
                                            page * PAGE_SIZE + index
                                    )
                            )
                            .bounds(
                                    leftPos + x,
                                    topPos + y,
                                    145,
                                    20
                            )
                            .build()
            );
        }

        previousButton = addRenderableWidget(

                Button.builder(
                                Component.literal("<"),
                                button -> changePage(-1)
                        )
                        .bounds(
                                leftPos + 8,
                                topPos + 135,
                                36,
                                20
                        )
                        .build()
        );

        nextButton = addRenderableWidget(

                Button.builder(
                                Component.literal(">"),
                                button -> changePage(1)
                        )
                        .bounds(
                                leftPos + 266,
                                topPos + 135,
                                36,
                                20
                        )
                        .build()
        );

        updateButtons();
    }

    private int pageCount() {

        return (CLIPS.length + PAGE_SIZE - 1)
                / PAGE_SIZE;
    }

    private void changePage(int direction) {

        page = Math.clamp(
                page + direction,
                0,
                pageCount() - 1
        );

        updateButtons();
    }

    private void updateButtons() {

        for (int i = 0; i < PAGE_SIZE; i++) {

            int index = page * PAGE_SIZE + i;

            boolean valid = index < CLIPS.length;

            animationButtons[i].visible = valid;
            animationButtons[i].active = valid;

            if (valid) {

                animationButtons[i].setMessage(
                        Component.translatable(
                                CLIPS[index].animation
                        )
                );
            }
        }

        previousButton.active = page > 0;

        nextButton.active = page < pageCount() - 1;
    }

    private void selectAnimation(int index) {

        if (index < 0 || index >= CLIPS.length) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.gameMode != null) {

            minecraft.gameMode.handleInventoryButtonClick(
                    menu.containerId,
                    index
            );
        }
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

        graphics.fill(
                leftPos,
                topPos,
                leftPos + imageWidth,
                topPos + imageHeight,
                0xFF252B33
        );

        graphics.fill(
                leftPos + 5,
                topPos + 5,
                leftPos + imageWidth - 5,
                topPos + 25,
                0xFF182D30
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
                11,
                0xFF90D8CF,
                false
        );

        String pageText =
                (page + 1) + " / " + pageCount();

        graphics.text(
                font,
                Component.literal(pageText),
                (imageWidth - font.width(pageText)) / 2,
                141,
                0xFFFFFFFF,
                false
        );
    }
}