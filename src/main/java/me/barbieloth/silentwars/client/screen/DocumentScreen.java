package me.barbieloth.silentwars.client.screen;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.client.renderer.StampPatternRenderer;
import me.barbieloth.silentwars.document.DocumentData;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.menu.DocumentMenu;
import me.barbieloth.silentwars.network.SaveDocumentPayload;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

public class DocumentScreen
        extends AbstractContainerScreen<DocumentMenu> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "textures/gui/gui_document.png"
            );

    private static final int INK_COLOR = 0xFF302820;
    private static final int STAMP_COLOR = 0xFF963A35;

    private static final int LINES_PER_PAGE = 11;

    private final DocumentData data;

    private final List<DocumentMenu.StampChoice> stamps;

    private EditBox titleBox;
    private MultiLineEditBox textBox;

    private Button saveButton;
    private Button signButton;
    private Button stampButton;

    private Button previousPageButton;
    private Button nextPageButton;

    private int selectedStamp = -1;
    private int page = 0;

    private List<FormattedCharSequence> lines = List.of();

    public DocumentScreen(
            DocumentMenu menu,
            Inventory inventory,
            Component title
    ) {

        super(menu, inventory, title, 176, 220);

        this.data = menu.getInitialData();

        this.stamps = menu.getAvailableStamps();
    }

    @Override
    protected void init() {

        super.init();

        if (data.isSigned()) {

            initReader();

        } else {

            initEditor();
        }
    }

    private void initEditor() {

        String currentTitle = titleBox == null
                ? data.title()
                : titleBox.getValue();

        String currentText = textBox == null
                ? data.text()
                : textBox.getValue();

        titleBox = new EditBox(
                font,
                leftPos + 8,
                topPos + 15,
                160,
                18,
                Component.translatable(
                        "label.silentwars.document_title"
                )
        );

        titleBox.setMaxLength(
                DocumentData.MAX_TITLE_LENGTH
        );

        titleBox.setBordered(false);

        titleBox.setTextColor(INK_COLOR);

        titleBox.setTextShadow(false);

        titleBox.setValue(currentTitle);

        addRenderableWidget(titleBox);

        textBox = MultiLineEditBox.builder()
                .setX(leftPos + 6)
                .setY(topPos + 39)
                .setTextColor(INK_COLOR)
                .setTextShadow(false)
                .setCursorColor(INK_COLOR)
                .setShowBackground(false)
                .setShowDecorations(false)
                .setPlaceholder(
                        Component.translatable(
                                "label.silentwars.document_text"
                        )
                )
                .build(
                        font,
                        164,
                        107,
                        Component.translatable(
                                "label.silentwars.document_text"
                        )
                );

        textBox.setCharacterLimit(
                DocumentData.MAX_TEXT_LENGTH
        );

        textBox.setValue(currentText);

        addRenderableWidget(textBox);

        stampButton = addRenderableWidget(
                Button.builder(
                                getStampButtonText(),
                                button -> selectNextStamp()
                        )
                        .bounds(
                                leftPos + 8,
                                topPos + 159,
                                116,
                                20
                        )
                        .build()
        );

        stampButton.active = !stamps.isEmpty();

        saveButton = addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "button.silentwars.document_save"
                                ),
                                button -> save(false)
                        )
                        .bounds(
                                leftPos + 8,
                                topPos + 193,
                                78,
                                20
                        )
                        .build()
        );

        signButton = addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "button.silentwars.document_sign"
                                ),
                                button -> save(true)
                        )
                        .bounds(
                                leftPos + 90,
                                topPos + 193,
                                78,
                                20
                        )
                        .build()
        );

        titleBox.setResponder(value -> updateButtons());

        textBox.setValueListener(value -> updateButtons());

        updateButtons();

        setInitialFocus(titleBox);
    }

    private void initReader() {

        lines = font.split(
                Component.literal(data.text()),
                160
        );

        previousPageButton = addRenderableWidget(
                Button.builder(
                                Component.literal("<"),
                                button -> changePage(-1)
                        )
                        .bounds(
                                leftPos + 8,
                                topPos + 193,
                                35,
                                20
                        )
                        .build()
        );

        nextPageButton = addRenderableWidget(
                Button.builder(
                                Component.literal(">"),
                                button -> changePage(1)
                        )
                        .bounds(
                                leftPos + 133,
                                topPos + 193,
                                35,
                                20
                        )
                        .build()
        );

        page = Math.min(page, getPageCount() - 1);

        updatePageButtons();
    }

    private int getPageCount() {

        return Math.max(
                1,
                (lines.size() + LINES_PER_PAGE - 1)
                        / LINES_PER_PAGE
        );
    }

    private void changePage(int direction) {

        page = Math.max(
                0,
                Math.min(
                        page + direction,
                        getPageCount() - 1
                )
        );

        updatePageButtons();
    }

    private void updatePageButtons() {

        previousPageButton.active = page > 0;

        nextPageButton.active =
                page < getPageCount() - 1;
    }

    private Component getStampButtonText() {

        if (selectedStamp == -1) {

            return Component.translatable(
                    "button.silentwars.document_no_stamp"
            );
        }

        return Component.translatable(
                "button.silentwars.document_stamp",
                selectedStamp + 1,
                stamps.size()
        );
    }

    private void selectNextStamp() {

        selectedStamp++;

        if (selectedStamp >= stamps.size()) {
            selectedStamp = -1;
        }

        stampButton.setMessage(
                getStampButtonText()
        );
    }

    private String getSelectedPattern() {

        if (selectedStamp == -1) {
            return StampPattern.EMPTY;
        }

        return stamps.get(selectedStamp).pattern();
    }

    private void updateButtons() {

        String title = titleBox.getValue().strip();

        String text = textBox.getValue();

        boolean valid =
                DocumentData.isValidTitle(title)
                        && DocumentData.isValidText(text);

        saveButton.active = valid;

        signButton.active =
                valid
                        && !title.isBlank()
                        && !text.isBlank();
    }

    private void save(boolean sign) {

        String title = titleBox.getValue().strip();

        String text = textBox.getValue();

        int slot = -1;

        String pattern = StampPattern.EMPTY;

        if (sign && selectedStamp != -1) {

            DocumentMenu.StampChoice stamp =
                    stamps.get(selectedStamp);

            slot = stamp.slot();

            pattern = stamp.pattern();
        }

        ClientPacketDistributor.sendToServer(
                new SaveDocumentPayload(
                        menu.containerId,
                        title,
                        text,
                        sign,
                        slot,
                        pattern
                )
        );
    }

    @Override
    public boolean keyPressed(KeyEvent event) {

        if (!data.isSigned()
                && !event.isEscape()
                && !event.isCycleFocus()) {

            if (titleBox.isFocused()) {

                titleBox.keyPressed(event);

                return true;
            }

            if (textBox.isFocused()) {

                textBox.keyPressed(event);

                return true;
            }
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
                41,
                18,
                imageWidth,
                imageHeight,
                256,
                256
        );

        graphics.fill(
                leftPos + 8,
                topPos + 35,
                leftPos + 168,
                topPos + 36,
                0xFFC8C0AD
        );

        graphics.fill(
                leftPos + 8,
                topPos + 147,
                leftPos + 168,
                topPos + 148,
                0xFFC8C0AD
        );
    }

    @Override
    protected void extractLabels(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {

        if (data.isSigned()) {

            drawReader(graphics);

        } else {

            drawEditor(graphics);
        }
    }

    private void drawEditor(
            GuiGraphicsExtractor graphics
    ) {

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.document_title"
                ),
                8,
                5,
                0xFF827767,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.document_unsigned"
                ),
                8,
                150,
                INK_COLOR,
                false
        );

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.document_sign_warning"
                ),
                8,
                182,
                STAMP_COLOR,
                false
        );

        drawStamp(
                graphics,
                getSelectedPattern()
        );
    }

    private void drawReader(
            GuiGraphicsExtractor graphics
    ) {

        String documentTitle = data.title();

        if (font.width(documentTitle) > 160) {

            documentTitle = font.plainSubstrByWidth(
                    documentTitle,
                    148
            ) + "...";
        }

        graphics.text(
                font,
                Component.literal(documentTitle),
                8,
                20,
                INK_COLOR,
                false
        );

        int start = page * LINES_PER_PAGE;

        int end = Math.min(
                start + LINES_PER_PAGE,
                lines.size()
        );

        for (int i = start; i < end; i++) {

            graphics.text(
                    font,
                    lines.get(i),
                    8,
                    42 + (i - start) * 9,
                    INK_COLOR,
                    false
            );
        }

        DocumentData.Signature signature =
                data.signature().orElseThrow();

        graphics.text(
                font,
                Component.translatable(
                        "label.silentwars.document_signed_by"
                ),
                8,
                154,
                INK_COLOR,
                false
        );

        graphics.text(
                font,
                Component.literal(signature.authorName()),
                8,
                167,
                0xFF303F70,
                false
        );

        drawStamp(
                graphics,
                signature.stamp()
        );

        String pageText =
                (page + 1) + " / " + getPageCount();

        graphics.text(
                font,
                Component.literal(pageText),
                88 - font.width(pageText) / 2,
                199,
                INK_COLOR,
                false
        );
    }

    private void drawStamp(
            GuiGraphicsExtractor graphics,
            String pattern
    ) {

        if (!StampPattern.isValid(pattern)
                || StampPattern.isEmpty(pattern)) {

            return;
        }

        StampPatternRenderer.draw(
                graphics,
                pattern,
                134,
                153,
                2,
                STAMP_COLOR
        );
    }
}