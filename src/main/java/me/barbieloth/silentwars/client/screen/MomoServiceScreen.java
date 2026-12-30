package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.MomoServiceMenu;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import me.barbieloth.silentwars.momo.hardware.MomoServiceLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import me.barbieloth.silentwars.network.MomoServiceActionPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;
import me.barbieloth.silentwars.momo.hardware.MomoWear;

public class MomoServiceScreen
        extends AbstractContainerScreen<MomoServiceMenu> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/momo_service.png"
            );

    private static final Identifier OVERLAYS =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/momo_service_overlays.png"
            );

    private static final int TEXTURE_WIDTH = 512;
    private static final int TEXTURE_HEIGHT = 256;

    private static final int TEXT_COLOR = 0xFFD6E8EE;
    private static final int GREEN = 0xFF60DDAA;
    private static final int RED = 0xFFFF7777;
    private static final int SECONDARY = 0xFF91ABB7;

    private int selectedPanel = -1;
    private int previousMask;

    private boolean consumedPress;

    public MomoServiceScreen(
            MomoServiceMenu menu,
            Inventory inventory,
            Component title
    ) {

        super(
                menu,
                inventory,
                title,
                MomoServiceLayout.WIDTH,
                MomoServiceLayout.HEIGHT
        );
    }

    @Override
    protected void init() {

        super.init();

        previousMask = 0;

        updateSelection();
    }

    private void sendButton(int id) {

        SilentWars.LOGGER.info(
                "[Momo Service Client] Action: {}, Container: {}",
                id,
                menu.containerId
        );

        ClientPacketDistributor.sendToServer(
                new MomoServiceActionPayload(
                        menu.containerId,
                        id
                )
        );
    }

    private void updateSelection() {

        int mask = menu.getPanelMask();

        int newlyOpened = mask & ~previousMask;

        if (newlyOpened != 0) {

            selectedPanel =
                    Integer.numberOfTrailingZeros(
                            newlyOpened
                    );

        } else if (selectedPanel == -1
                || !menu.isPanelOpen(selectedPanel)) {

            selectedPanel = mask == 0
                    ? -1
                    : Integer.numberOfTrailingZeros(mask);
        }

        previousMask = mask;
    }

    @Override
    protected void containerTick() {

        super.containerTick();

        updateSelection();
    }

    @Override
    public boolean mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick
    ) {

        consumedPress = false;

        double mouseX = event.x() - leftPos;
        double mouseY = event.y() - topPos;

        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {

            if (MomoServiceLayout.WAKE.contains(
                    mouseX,
                    mouseY
            )) {

                sendButton(MomoServiceMenu.WAKE_BUTTON);

                consumedPress = true;

                return true;
            }

            int hatch = MomoServiceLayout.findHatch(
                    mouseX,
                    mouseY
            );

            if (hatch >= 0) {

                if (!menu.hasToolOnCursor()
                        && menu.isPanelOpen(hatch)
                        && MomoServiceLayout.hatch(hatch)
                        .containsSlot(mouseX, mouseY)) {

                    selectedPanel = hatch;

                    return super.mouseClicked(
                            event,
                            doubleClick
                    );
                }

                sendButton(hatch);

                consumedPress = true;

                return true;
            }
        }

        return super.mouseClicked(
                event,
                doubleClick
        );
    }

    @Override
    public boolean mouseDragged(
            MouseButtonEvent event,
            double dragX,
            double dragY
    ) {

        if (consumedPress) {
            return true;
        }

        return super.mouseDragged(
                event,
                dragX,
                dragY
        );
    }

    @Override
    public boolean mouseReleased(
            MouseButtonEvent event
    ) {

        if (consumedPress) {

            consumedPress = false;

            return true;
        }

        return super.mouseReleased(event);
    }

    private void drawOverlay(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int u,
            int v,
            int width,
            int height
    ) {

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                OVERLAYS,

                leftPos + x,
                topPos + y,

                u,
                v,

                width,
                height,

                TEXTURE_WIDTH,
                TEXTURE_HEIGHT
        );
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

                imageWidth,
                imageHeight,

                TEXTURE_WIDTH,
                TEXTURE_HEIGHT
        );

        double localX = mouseX - leftPos;
        double localY = mouseY - topPos;

        for (int i = 0; i < 6; i++) {

            MomoServiceLayout.Hatch hatch =
                    MomoServiceLayout.hatch(i);

            if (menu.isPanelOpen(i)) {

                drawOverlay(
                        graphics,
                        hatch.x(),
                        hatch.y(),
                        hatch.x(),
                        hatch.y(),
                        hatch.width(),
                        hatch.height()
                );
            }

            if (menu.hasServiceTool()
                    && hatch.contains(localX, localY)) {

                drawOutline(
                        graphics,
                        hatch,
                        GREEN
                );
            }
        }

        if (selectedPanel >= 0
                && menu.isPanelOpen(selectedPanel)) {

            drawOverlay(
                    graphics,
                    164,
                    38,
                    164,
                    38,
                    146,
                    81
            );
        }

        int wakeV = !menu.canWake()
                ? 173
                : MomoServiceLayout.WAKE.contains(
                localX,
                localY
        )
                ? 149
                : 125;

        drawOverlay(
                graphics,
                173,
                125,
                173,
                wakeV,
                128,
                20
        );
    }

    private void drawOutline(
            GuiGraphicsExtractor graphics,
            MomoServiceLayout.Hatch hatch,
            int color
    ) {

        int x = leftPos + hatch.x();
        int y = topPos + hatch.y();

        int w = hatch.width();
        int h = hatch.height();

        graphics.fill(
                x,
                y,
                x + w,
                y + 1,
                color
        );

        graphics.fill(
                x,
                y + h - 1,
                x + w,
                y + h,
                color
        );

        graphics.fill(
                x,
                y,
                x + 1,
                y + h,
                color
        );

        graphics.fill(
                x + w - 1,
                y,
                x + w,
                y + h,
                color
        );
    }

    @Override
    protected void extractLabels(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {

        drawText(
                graphics,
                "label.silentwars.momo_terminal",
                173,
                18,
                TEXT_COLOR
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.momo_energy",
                        menu.getEnergyPercent()
                ),
                173,
                29,
                menu.getEnergyPercent() <= 15
                        ? RED
                        : GREEN,
                false
        );

        if (selectedPanel >= 0
                && menu.isPanelOpen(selectedPanel)) {

            drawDiagnostics(graphics);

        } else {

            drawTerminal(graphics);
        }
        String status = menu.getActionStatusKey();

        if (!status.isEmpty()) {

            drawText(
                    graphics,
                    status,
                    172,
                    112,
                    RED
            );
        }
        Component wakeText =
                Component.translatable(
                        "button.silentwars.momo_wake"
                );

        graphics.text(
                font,
                wakeText,
                237 - font.width(wakeText) / 2,
                131,
                menu.canWake()
                        ? TEXT_COLOR
                        : SECONDARY,
                false
        );
    }

    private void drawDiagnostics(
            GuiGraphicsExtractor graphics
    ) {

        int index = selectedPanel;

        boolean installed = menu.isPartInstalled(index);

        int wear = menu.getPartWear(index);

        int color = !installed || wear >= MomoWear.CRITICAL
                ? RED
                : wear >= 5000
                ? 0xFFE8BA48
                : GREEN;

        var panel = Component.translatable(MomoPart.values()[index].translationKey());
        if (installed) {

            panel.append(" · " + MomoPart.generation(menu.getSlot(index).getItem()).label);
        }

        graphics.text(font, panel, 172, 44, GREEN, false);

        drawText(
                graphics,
                "label.silentwars.momo_diag_component." + index,
                172,
                58,
                TEXT_COLOR
        );

        String condition = !installed
                ? "label.silentwars.momo_diag_missing"
                : wear >= MomoWear.MAX
                ? "label.silentwars.momo_diag_broken"
                : wear >= MomoWear.CRITICAL
                ? "label.silentwars.momo_diag_critical"
                : wear >= 5000
                ? "label.silentwars.momo_diag_worn"
                : "label.silentwars.momo_diag_installed";

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.momo_diag_condition",
                        Component.translatable(condition)
                ),
                172,
                72,
                color,
                false
        );

        if (!installed) {

            return;
        }

        graphics.text(
                font,
                Component.translatable(
                        "tooltip.silentwars.momo_part_wear",
                        MomoWear.format(wear)
                ),
                172,
                86,
                color,
                false
        );

        graphics.fill(
                172,
                95,
                300,
                98,
                0xFF263640
        );

        int remainingWidth = Math.round(
                128.0F * (
                        1.0F - wear / (float) MomoWear.MAX
                )
        );

        graphics.fill(
                172,
                95,
                172 + remainingWidth,
                98,
                color
        );

        drawText(
                graphics,
                "label.silentwars.momo_diag_model",
                172,
                100,
                SECONDARY
        );
    }

    private void drawTerminal(
            GuiGraphicsExtractor graphics
    ) {

        drawText(
                graphics,
                "label.silentwars.momo_diag_tool",
                173,
                52,
                TEXT_COLOR
        );

        drawText(
                graphics,
                "label.silentwars.momo_diag_click",
                173,
                64,
                TEXT_COLOR
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.momo_diag_parts",
                        menu.getInstalledCount()
                ),
                173,
                84,
                SECONDARY,
                false
        );

        if (menu.canWake()) {

            drawText(
                    graphics,
                    "label.silentwars.momo_diag_ready",
                    173,
                    101,
                    GREEN
            );

        } else if (menu.getEnergyPercent() < 1) {

            drawText(
                    graphics,
                    "label.silentwars.momo_diag_low",
                    173,
                    101,
                    RED
            );
        }
    }

    private void drawText(
            GuiGraphicsExtractor graphics,
            String key,
            int x,
            int y,
            int color
    ) {

        graphics.text(
                font,
                Component.translatable(key),
                x,
                y,
                color,
                false
        );
    }
}
