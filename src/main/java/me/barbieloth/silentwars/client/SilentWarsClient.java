package me.barbieloth.silentwars.client;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.client.screen.*;
import me.barbieloth.silentwars.items.TransceiverItem;
import me.barbieloth.silentwars.network.ChangeFrequencyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import me.barbieloth.silentwars.registry.ModMenus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import me.barbieloth.silentwars.tooltip.StampTooltip;
import me.barbieloth.silentwars.client.tooltip.ClientStampTooltip;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import me.barbieloth.silentwars.client.renderer.PlotterRenderer;
import me.barbieloth.silentwars.client.renderer.TowerPlatformRenderer;
import me.barbieloth.silentwars.registry.ModBlockEntities;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import me.barbieloth.silentwars.items.RadioReceiverItem;
import me.barbieloth.silentwars.registry.ModEntities;
import me.barbieloth.silentwars.client.renderer.MomoRenderer;
import me.barbieloth.silentwars.client.screen.MomoActivationScreen;
import me.barbieloth.silentwars.client.renderer.MomoInactiveRenderer;

@Mod(value = SilentWars.MODID, dist = Dist.CLIENT)
public class SilentWarsClient {
    public SilentWarsClient(IEventBus modBus) {
        modBus.addListener(SilentWarsClient::registerRenderers);
        modBus.addListener(SilentWarsClient::registerScreens);
        modBus.addListener(SilentWarsClient::registerTooltips);
        modBus.addListener(WorldMapClient::registerKeys);

        modBus.addListener(WorldMapClient::registerPayloads);

        me.barbieloth.silentwars.industry.LogicBoardItem.openEditor = () ->
                net.minecraft.client.Minecraft.getInstance().gui.setScreen(new me.barbieloth.silentwars.client.screen.BoardScreen());
        NeoForge.EVENT_BUS.addListener(WorldMapClient::tick);
        modBus.addListener(me.barbieloth.silentwars.client.renderer.WireRenderer::layers);
        NeoForge.EVENT_BUS.addListener(me.barbieloth.silentwars.client.renderer.WireRenderer::tick);
        NeoForge.EVENT_BUS.addListener(me.barbieloth.silentwars.client.renderer.WireRenderer::extract);
        NeoForge.EVENT_BUS.addListener(me.barbieloth.silentwars.client.renderer.WireRenderer::render);
        modBus.addListener(SilentWarsClient::registerBlockEntityRenderers);NeoForge.EVENT_BUS.addListener(SilentWarsClient::onScroll);
    }

    private static void registerRenderers(
            RegisterSpecialModelRendererEvent event
    ) {
        event.register(
                Identifier.fromNamespaceAndPath(
                        SilentWars.MODID,
                        "transceiver_screen"
                ),
                TransceiverScreenRenderer.Unbaked.MAP_CODEC
        );
    }

    private static void onScroll(
            InputEvent.MouseScrollingEvent event
    ) {

        Minecraft minecraft = Minecraft.getInstance();

        var player = minecraft.player;

        if (player == null

                || minecraft.gui.screen() != null

                || !player.isShiftKeyDown()

                || event.getScrollDeltaY() == 0) {

            return;
        }

        var item = player.getMainHandItem().getItem();

        if (!(item instanceof TransceiverItem)

                && !(item instanceof RadioReceiverItem)) {

            return;
        }

        boolean fine =
                minecraft.options.keySprint.isDown();

        ClientPacketDistributor.sendToServer(
                new ChangeFrequencyPayload(
                        event.getScrollDeltaY() > 0
                                ? 1
                                : -1,
                        fine
                )
        );

        event.setCanceled(true);
    }
    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.GRID_MENU.get(), me.barbieloth.silentwars.client.screen.GridScreen::new);
        event.register(
                ModMenus.ENVELOPE_MENU.get(),
                EnvelopeScreen::new
        );
        event.register(
                ModMenus.MONEY_MENU.get(),
                MoneyScreen::new
        );
        event.register(
                ModMenus.STAMP_EDITOR_MENU.get(),
                StampEditorScreen::new
        );
        event.register(
                ModMenus.SEAL_PACK_EDITOR_MENU.get(),
                SealPackEditorScreen::new
        );
        event.register(
                ModMenus.DOCUMENT_MENU.get(),
                DocumentScreen::new
        );
        event.register(
                ModMenus.TOWER_MENU.get(),
                TowerScreen::new
        );
        event.register(ModMenus.MOMO_REMOTE_MENU.get(), MomoRemoteScreen::new);
        event.register(ModMenus.MOMO_CARGO_MENU.get(), MomoCargoScreen::new);
        event.register(
                ModMenus.MOMO_MENU.get(),
                MomoScreen::new
        );
        event.register(
                ModMenus.MOMO_ACTIVATION_MENU.get(),
                MomoActivationScreen::new
        );
        event.register(
                ModMenus.MOMO_SERVICE_MENU.get(),
                MomoServiceScreen::new
        );
    }
    private static void registerTooltips(
            RegisterClientTooltipComponentFactoriesEvent event
    ) {
        event.register(
                StampTooltip.class,
                ClientStampTooltip::new
        );
    }
    private static void registerBlockEntityRenderers(
            EntityRenderersEvent.RegisterRenderers event
    ) {
        event.registerBlockEntityRenderer(
                ModBlockEntities.TOWER_PLATFORM.get(),
                TowerPlatformRenderer::new
        );
        event.registerBlockEntityRenderer(ModBlockEntities.GRID.get(),
                PlotterRenderer::new);
        event.registerEntityRenderer(
                ModEntities.MOMO.get(),
                context -> new MomoRenderer<>(context)
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.MOMO_INACTIVE.get(),
                MomoInactiveRenderer::new
        );
    }
}
