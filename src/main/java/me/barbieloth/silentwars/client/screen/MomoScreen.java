package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.menu.MomoMenu;

import momo.motion.MomoDirector;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

public class MomoScreen extends AbstractContainerScreen<MomoMenu> {

    private static final Identifier ANIMATION_TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/momo_animations.png"
            );
    private Button shutdownButton;
    private Button transferButton;
    private static final Identifier OUTFIT_TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/momo_outfit.png"
            );

    private static final MomoDirector.Clip[] CLIPS =
            MomoDirector.Clip.values();

    private static final MomoDirector.Layer[] LAYERS =
            MomoDirector.Layer.values();

    private static final int PAGE_SIZE = 8;

    private static final int PAGE_COUNT =
            (CLIPS.length + PAGE_SIZE - 1) / PAGE_SIZE;

    private final Button[] animations = new Button[PAGE_SIZE];

    private final Button[] clothes = new Button[LAYERS.length];

    private Button animationsTab;
    private Button outfitTab;
    private Button previous;
    private Button next;

    private boolean outfitPage;
    private int page;

    public MomoScreen(
            MomoMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title, 310, 222);
    }

    @Override
    protected void init() {
        super.init();

        animationsTab = addButton(
                Component.translatable(
                        "button.silentwars.momo_animations"
                ),
                9, 26, 144, 20,
                button -> showOutfit(false)
        );

        outfitTab = addButton(
                Component.translatable(
                        "button.silentwars.momo_outfit"
                ),
                157, 26, 144, 20,
                button -> showOutfit(true)
        );

        for (int i = 0; i < animations.length; i++) {
            final int index = i;

            animations[i] = addButton(
                    Component.empty(),
                    9 + 148 * (i % 2),
                    53 + 23 * (i / 2),
                    144,
                    20,
                    button -> sendButton(
                            page * PAGE_SIZE + index
                    )
            );
        }

        previous = addButton(
                Component.literal("<"),
                9, 150, 34, 20,
                button -> {
                    if (page > 0) {
                        page--;
                        refresh();
                    }
                }
        );

        next = addButton(
                Component.literal(">"),
                267, 150, 34, 20,
                button -> {
                    if (page + 1 < PAGE_COUNT) {
                        page++;
                        refresh();
                    }
                }
        );

        for (int i = 0; i < LAYERS.length; i++) {
            final int index = i;

            clothes[i] = addButton(
                    Component.empty(),
                    138,
                    52 + 24 * i,
                    163,
                    20,
                    button -> sendButton(
                            MomoMenu.OUTFIT_BUTTON_OFFSET + index
                    )
            );
        }
        shutdownButton = addButton(
                Component.translatable(
                        "button.silentwars.momo_shutdown"
                ),
                9, 196, 144, 20,
                button -> sendButton(MomoMenu.SHUTDOWN_BUTTON)
        );

        transferButton = addButton(
                Component.translatable(
                        "button.silentwars.momo_transfer"
                ),
                157, 196, 144, 20,
                button -> sendButton(MomoMenu.TRANSFER_BUTTON)
        );

        updateSecurity();
        refresh();
    }

    private Button addButton(
            Component label,
            int x,
            int y,
            int width,
            int height,
            Button.OnPress action
    ) {
        return addRenderableWidget(
                Button.builder(label, action)
                        .bounds(
                                leftPos + x,
                                topPos + y,
                                width,
                                height
                        )
                        .build()
        );
    }

    private void showOutfit(boolean show) {
        outfitPage = show;

        refresh();
    }

    private void refresh() {
        animationsTab.active = outfitPage;
        outfitTab.active = !outfitPage;

        for (int i = 0; i < animations.length; i++) {
            int index = page * PAGE_SIZE + i;

            Button button = animations[i];

            button.visible =
                    !outfitPage && index < CLIPS.length;

            if (index < CLIPS.length) {
                String key = CLIPS[index].name()
                        .toLowerCase(Locale.ROOT);

                button.setMessage(
                        Component.translatableWithFallback(
                                "animation.silentwars.momo." + key,
                                key.replace('_', ' ')
                        )
                );
            }
        }

        previous.visible = !outfitPage;
        next.visible = !outfitPage;

        previous.active = page > 0;
        next.active = page + 1 < PAGE_COUNT;

        for (Button button : clothes) {
            button.visible = outfitPage;
        }

        updateClothes();
        updateSecurity();
    }

    private void updateClothes() {
        for (int i = 0; i < LAYERS.length; i++) {

            String key = LAYERS[i].name()
                    .toLowerCase(Locale.ROOT);

            boolean visible = menu.isLayerVisible(i);

            clothes[i].setMessage(
                    Component.translatable(
                            "momo.silentwars.layer." + key
                    ).append(": ").append(
                            Component.translatable(
                                    visible
                                            ? "label.silentwars.momo_on"
                                            : "label.silentwars.momo_off"
                            ).withColor(
                                    visible
                                            ? 0x88DD99
                                            : 0xDC8899
                            )
                    )
            );
        }
    }

    private void sendButton(int id) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(
                    menu.containerId,
                    id
            );
        }
    }

    @Override
    protected void containerTick() {

        super.containerTick();

        updateSecurity();

        if (outfitPage) {
            updateClothes();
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

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                outfitPage
                        ? OUTFIT_TEXTURE
                        : ANIMATION_TEXTURE,
                leftPos,
                topPos,
                0,
                0,
                310,
                180,
                310,
                180
        );

        graphics.fill(
                leftPos,
                topPos + 180,
                leftPos + 310,
                topPos + 222,
                0xFFAD7397
        );

        graphics.fill(
                leftPos + 2,
                topPos + 181,
                leftPos + 308,
                topPos + 220,
                0xFF251C2D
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
                28,
                10,
                0xFFFFEAF3,
                false
        );

        if (!outfitPage) {
            String pageText =
                    (page + 1) + " / " + PAGE_COUNT;

            graphics.text(
                    font,
                    Component.literal(pageText),
                    155 - font.width(pageText) / 2,
                    156,
                    0xFFFFD6E9,
                    false
            );
        }
        graphics.text(
                font,
                Component.translatable(
                        menu.isTransferPending()
                                ? "label.silentwars.momo_transfer_pending"
                                : menu.hasAccessKey()
                                ? "label.silentwars.momo_key_authorized"
                                : "label.silentwars.momo_key_missing"
                ),
                9,
                185,
                menu.hasAccessKey()
                        ? 0xFF88DD99
                        : 0xFFDC8899,
                false
        );
    }
    private void updateSecurity() {

        shutdownButton.active = menu.hasAccessKey();

        transferButton.active =
                menu.hasAccessKey()
                        || menu.isTransferPending();

        transferButton.setMessage(
                Component.translatable(
                        menu.isTransferPending()
                                ? "button.silentwars.momo_cancel_transfer"
                                : "button.silentwars.momo_transfer"
                )
        );

        for (int i = 0; i < animations.length; i++) {

            int index = page * PAGE_SIZE + i;

            animations[i].active =
                    index != MomoDirector.Clip.SHUTDOWN.ordinal()
                            || menu.hasAccessKey();
        }
    }
}