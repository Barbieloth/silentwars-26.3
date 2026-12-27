package me.barbieloth.silentwars.client.screen;

import com.mojang.blaze3d.platform.NativeImage;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.client.WorldMapClient;
import me.barbieloth.silentwars.client.map.WorldMapTerrain;
import me.barbieloth.silentwars.network.TowerMapPayload;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;
import me.barbieloth.silentwars.tower.antenna.AntennaType;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class WorldMapScreen extends Screen {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    SilentWars.MODID,
                    "dynamic_world_map"
            );

    private static final int TW = 320;
    private static final int TH = 192;

    private static final int GREEN = 0xFF53D99A;
    private static final int GRAY = 0xFF87949A;

    private final int[] pixels = new int[TW * TH];

    private final ClientLevel level;

    private DynamicTexture texture;

    private List<TowerMapPayload.Tower> towers =
            List.of();

    private double centerX;
    private double centerZ;

    private double scale = 4.0;

    private boolean dragging;
    private boolean dirty = true;

    private int ticks;

    public WorldMapScreen() {

        super(
                Component.translatable(
                        "screen.silentwars.world_map"
                )
        );

        Minecraft minecraft = Minecraft.getInstance();

        level = minecraft.level;

        if (minecraft.player != null) {

            centerX = minecraft.player.getX();
            centerZ = minecraft.player.getZ();
        }
    }

    @Override
    protected void init() {

        if (texture == null) {

            texture = new DynamicTexture(
                    "Silent Wars world map",
                    TW,
                    TH,
                    true
            );

            minecraft.getTextureManager()
                    .register(TEXTURE, texture);

            requestTowers();
        }

        dirty = true;
    }

    private void requestTowers() {

        ClientPacketDistributor.sendToServer(
                new TowerMapPayload.Request()
        );
    }

    public void receive(TowerMapPayload payload) {

        towers = payload.towers();

        dirty = true;
    }

    @Override
    public void tick() {

        if (minecraft.level != level
                || minecraft.player == null) {

            onClose();

            return;
        }

        ticks++;

        if (ticks % 40 == 0) {

            requestTowers();
        }

        if (ticks % 5 == 0) {

            dirty = true;
        }
    }

    private double worldX(double screenX) {

        return centerX
                + (screenX - width / 2.0) * scale;
    }

    private double worldZ(double screenY) {

        return centerZ
                + (screenY - height / 2.0) * scale;
    }

    private double screenX(double x) {

        return width / 2.0
                + (x - centerX) / scale;
    }

    private double screenY(double z) {

        return height / 2.0
                + (z - centerZ) / scale;
    }

    private void rebuildTexture() {

        if (level == null || texture == null) {
            return;
        }

        for (int y = 0; y < TH; y++) {

            for (int x = 0; x < TW; x++) {

                double sx =
                        (x + 0.5) * width / TW;

                double sy =
                        (y + 0.5) * height / TH;

                int wx = (int) Math.floor(worldX(sx));

                int wz = (int) Math.floor(worldZ(sy));

                pixels[y * TW + x] =
                        WorldMapTerrain.color(
                                level,
                                wx,
                                wz
                        );
            }
        }

        for (TowerMapPayload.Tower tower : towers) {

            for (TowerMapPayload.Port port : tower.ports()) {

                if (port.range() > 0) {

                    drawCoverage(tower, port);
                }
            }
        }

        NativeImage image = texture.getPixels();

        if (image == null) {
            return;
        }

        for (int y = 0; y < TH; y++) {

            for (int x = 0; x < TW; x++) {

                image.setPixel(
                        x,
                        y,
                        pixels[y * TW + x]
                );
            }
        }

        texture.upload();

        dirty = false;
    }

    private void drawCoverage(
            TowerMapPayload.Tower tower,
            TowerMapPayload.Port port
    ) {

        AntennaConfiguration config =
                port.configuration();

        AntennaType type =
                AntennaType.valueOf(config.antennaType());

        double originX =
                tower.position().getX() + 0.5;

        double originZ =
                tower.position().getZ() + 0.5;

        double radius = port.range();

        double radiusSquared = radius * radius;

        int minX = Math.max(
                0,
                (int) Math.floor(
                        screenX(originX - radius)
                                * TW / width
                )
        );

        int maxX = Math.min(
                TW - 1,
                (int) Math.ceil(
                        screenX(originX + radius)
                                * TW / width
                )
        );

        int minY = Math.max(
                0,
                (int) Math.floor(
                        screenY(originZ - radius)
                                * TH / height
                )
        );

        int maxY = Math.min(
                TH - 1,
                (int) Math.ceil(
                        screenY(originZ + radius)
                                * TH / height
                )
        );

        if (minX > maxX || minY > maxY) {
            return;
        }

        int color = coverageColor(type);

        double angle =
                Math.toRadians(config.azimuth());

        double directionX = Math.sin(angle);
        double directionZ = -Math.cos(angle);

        double cosine = Math.cos(
                Math.toRadians(type.getBeamWidth() / 2.0)
        );

        double cosineSquared = cosine * cosine;

        double outlineWidth =
                scale * Math.max(
                        (double) width / TW,
                        (double) height / TH
                ) * 1.6;

        double innerRadius = Math.max(
                0,
                radius - outlineWidth
        );

        double innerRadiusSquared =
                innerRadius * innerRadius;

        for (int y = minY; y <= maxY; y++) {

            double dz = worldZ(
                    (y + 0.5) * height / TH
            ) - originZ;

            for (int x = minX; x <= maxX; x++) {

                double dx = worldX(
                        (x + 0.5) * width / TW
                ) - originX;

                double distanceSquared =
                        dx * dx + dz * dz;

                if (distanceSquared > radiusSquared) {
                    continue;
                }

                if (type.isDirectional()) {

                    double dot =
                            dx * directionX
                                    + dz * directionZ;

                    if (dot < 0
                            || dot * dot
                            < distanceSquared * cosineSquared) {

                        continue;
                    }
                }

                boolean outline =
                        distanceSquared >= innerRadiusSquared;

                int opacity = outline ? 210 : 50;

                int index = y * TW + x;

                pixels[index] = blend(
                        pixels[index],
                        color,
                        opacity
                );
            }
        }
    }

    private static int coverageColor(AntennaType type) {

        return switch (type) {

            case OMNIDIRECTIONAL -> 0xFF53D99A;

            case SECTOR -> 0xFF64A8F3;

            case RADIO_RELAY -> 0xFFDEB45D;

            case MASSIVE_MIMO -> 0xFFAC86EE;

            case BROADCAST -> 0xFF52D8DD;

            case SATELLITE -> 0xFFE486B1;
        };
    }

    private static int blend(
            int background,
            int foreground,
            int opacity
    ) {

        int inverse = 255 - opacity;

        int r = (
                ((background >> 16) & 255) * inverse
                        + ((foreground >> 16) & 255) * opacity
        ) / 255;

        int g = (
                ((background >> 8) & 255) * inverse
                        + ((foreground >> 8) & 255) * opacity
        ) / 255;

        int b = (
                (background & 255) * inverse
                        + (foreground & 255) * opacity
        ) / 255;

        return 0xFF000000
                | (r << 16)
                | (g << 8)
                | b;
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {

        if (dirty) {

            rebuildTexture();
        }

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                0,
                0,
                0,
                0,
                width,
                height,
                TW,
                TH,
                TW,
                TH
        );

        TowerMapPayload.Tower hovered = null;

        double nearest = 64;

        for (TowerMapPayload.Tower tower : towers) {

            int x = (int) Math.round(
                    screenX(tower.position().getX() + 0.5)
            );

            int y = (int) Math.round(
                    screenY(tower.position().getZ() + 0.5)
            );

            if (x < 0 || x >= width
                    || y < 0 || y >= height) {

                continue;
            }

            drawTowerMarker(graphics, tower, x, y);

            double dx = mouseX - x;
            double dy = mouseY - y;

            double distance = dx * dx + dy * dy;

            if (distance <= nearest) {

                nearest = distance;

                hovered = tower;
            }
        }

        drawPlayer(graphics);

        drawInterface(graphics, mouseX, mouseY);

        if (hovered != null
                && mouseY >= 20
                && mouseY < height - 18) {

            drawTowerInfo(
                    graphics,
                    hovered,
                    mouseX,
                    mouseY
            );
        }
    }

    private boolean isOnline(
            TowerMapPayload.Tower tower
    ) {

        return tower.ports().stream()
                .anyMatch(port -> port.range() > 0);
    }

    private void drawTowerMarker(
            GuiGraphicsExtractor graphics,
            TowerMapPayload.Tower tower,
            int x,
            int y
    ) {

        int color = isOnline(tower) ? GREEN : GRAY;

        graphics.fill(
                x - 5, y - 5,
                x + 6, y + 6,
                0xFF10191C
        );

        graphics.fill(
                x - 1, y - 4,
                x + 2, y + 4,
                color
        );

        graphics.fill(
                x - 4, y - 2,
                x + 5, y,
                color
        );

        graphics.fill(
                x - 3, y + 3,
                x + 4, y + 4,
                color
        );
    }

    private void drawPlayer(
            GuiGraphicsExtractor graphics
    ) {

        if (minecraft.player == null) {
            return;
        }

        int x = (int) Math.round(
                screenX(minecraft.player.getX())
        );

        int y = (int) Math.round(
                screenY(minecraft.player.getZ())
        );

        if (x < 0 || x >= width
                || y < 0 || y >= height) {

            return;
        }

        graphics.fill(
                x - 3, y - 3,
                x + 4, y + 4,
                0xFF10191C
        );

        graphics.fill(
                x - 2, y - 2,
                x + 3, y + 3,
                0xFFFFFFFF
        );
    }

    private void drawInterface(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {

        graphics.fill(
                0, 0,
                width, 20,
                0xEE10191C
        );

        graphics.fill(
                0, height - 18,
                width, height,
                0xEE10191C
        );

        graphics.text(
                font,
                title,
                8, 6,
                0xFFFFFFFF,
                false
        );

        graphics.text(
                font,
                "N",
                width / 2,
                6,
                0xFFFFFFFF,
                false
        );

        String coordinates =
                "X: " + (int) Math.floor(worldX(mouseX))
                        + "  Z: "
                        + (int) Math.floor(worldZ(mouseY));

        graphics.text(
                font,
                coordinates,
                width - font.width(coordinates) - 8,
                height - 12,
                0xFFCFDBDE,
                false
        );

        String scaleText = String.format(
                Locale.ROOT,
                "1 px = %.1f m",
                scale
        );

        graphics.text(
                font,
                scaleText,
                8,
                height - 12,
                0xFFCFDBDE,
                false
        );
    }

    private void drawTowerInfo(
            GuiGraphicsExtractor graphics,
            TowerMapPayload.Tower tower,
            int mouseX,
            int mouseY
    ) {

        List<Component> lines = new ArrayList<>();

        lines.add(
                Component.translatable(
                        "map.silentwars.tower"
                )
        );

        lines.add(
                Component.translatable(
                        isOnline(tower)

                                ? tower.loaded()

                                ? "map.silentwars.active"

                                : "map.silentwars.autonomous"

                                : !tower.loaded()

                                ? "map.silentwars.unloaded"

                                : "map.silentwars.offline"
                )
        );

        lines.add(
                Component.literal(
                        "X: " + tower.position().getX()
                                + " Y: " + tower.position().getY()
                                + " Z: " + tower.position().getZ()
                )
        );

        lines.add(
                Component.translatable(
                        "map.silentwars.mast_height",
                        tower.height()
                )
        );

        for (TowerMapPayload.Port port : tower.ports()) {

            AntennaConfiguration config =
                    port.configuration();

            String type = config.antennaType()
                    .toLowerCase(Locale.ROOT);

            lines.add(
                    Component.literal(
                            (config.slot() + 1) + ". "
                    ).append(
                            Component.translatable(
                                    "item.silentwars."
                                            + type
                                            + "_antenna"
                            )
                    ).append(
                            port.range() > 0
                                    ? " [ON]"
                                    : " [OFF]"
                    )
            );

            lines.add(
                    Component.literal(
                            "   " + config.formatFrequency() + " MHz"
                                    + " | " + config.azimuth() + "°"
                                    + " | " + config.power() + "%"
                                    + " | " + port.range() + " m"
                    )
            );
        }

        int boxWidth = 0;

        for (Component line : lines) {

            boxWidth = Math.max(
                    boxWidth,
                    font.width(line)
            );
        }

        boxWidth += 12;

        int boxHeight = lines.size() * 10 + 12;

        int x = Math.max(
                2,
                Math.min(
                        mouseX + 12,
                        width - boxWidth - 2
                )
        );

        int y = Math.max(
                2,
                Math.min(
                        mouseY + 12,
                        height - boxHeight - 2
                )
        );

        graphics.fill(
                x, y,
                x + boxWidth,
                y + boxHeight,
                0xFF536B65
        );

        graphics.fill(
                x + 1, y + 1,
                x + boxWidth - 1,
                y + boxHeight - 1,
                0xF5111B1D
        );

        for (int i = 0; i < lines.size(); i++) {

            graphics.text(
                    font,
                    lines.get(i),
                    x + 6,
                    y + 6 + i * 10,
                    i == 0 ? GREEN : 0xFFD3DDE3,
                    false
            );
        }
    }

    @Override
    public boolean mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick
    ) {

        if (event.button() == 0) {

            dragging = true;

            return true;
        }

        return false;
    }

    @Override
    public boolean mouseDragged(
            MouseButtonEvent event,
            double deltaX,
            double deltaY
    ) {

        if (!dragging || event.button() != 0) {
            return false;
        }

        centerX -= deltaX * scale;
        centerZ -= deltaY * scale;

        dirty = true;

        return true;
    }

    @Override
    public boolean mouseReleased(
            MouseButtonEvent event
    ) {

        dragging = false;

        return true;
    }

    @Override
    public boolean mouseScrolled(
            double mouseX,
            double mouseY,
            double scrollX,
            double scrollY
    ) {

        double targetX = worldX(mouseX);
        double targetZ = worldZ(mouseY);

        scale = Math.clamp(
                scale * Math.pow(1.25, -scrollY),
                0.75,
                64.0
        );

        centerX = targetX
                - (mouseX - width / 2.0) * scale;

        centerZ = targetZ
                - (mouseY - height / 2.0) * scale;

        dirty = true;

        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {

        if (event.isEscape()
                || WorldMapClient.OPEN_MAP.matches(event)) {

            onClose();

            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {

        if (texture != null) {

            minecraft.getTextureManager()
                    .release(TEXTURE);

            texture = null;
        }

        super.removed();
    }
}