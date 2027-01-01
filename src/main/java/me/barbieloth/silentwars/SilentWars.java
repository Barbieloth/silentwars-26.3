package me.barbieloth.silentwars;

import com.mojang.logging.LogUtils;
import me.barbieloth.silentwars.chat.ChatHandler;
import me.barbieloth.silentwars.network.*;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import me.barbieloth.silentwars.registry.ModCreativeTabs;
import me.barbieloth.silentwars.registry.ModMenus;
import me.barbieloth.silentwars.registry.ModBlocks;
import me.barbieloth.silentwars.registry.ModBlockEntities;
import me.barbieloth.silentwars.tower.TowerLifecycleHandler;
import me.barbieloth.silentwars.config.ServerConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import me.barbieloth.silentwars.registry.ModEntities;

@Mod(SilentWars.MODID)
public class SilentWars {
    public static final String MODID = "silentwars";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SilentWars(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerConfig(
                ModConfig.Type.SYNCED,
                ServerConfig.SPEC,
                "silentwars-server.toml"
        );
        me.barbieloth.silentwars.registry.ModGameRules.RULES.register(modBus);
        ModComponents.COMPONENTS.register(modBus);
        me.barbieloth.silentwars.industry.Industry.register();
        modBus.addListener(me.barbieloth.silentwars.industry.BoardDesign::register);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModMenus.MENUS.register(modBus);
        modBus.addListener(SaveAntennaConfigPayload::register);
        modBus.addListener(SaveStampPayload::register);
        modBus.addListener(ChangeFrequencyPayload::register);
        modBus.addListener(ApplyStampPayload::register);
        modBus.addListener(SaveSealPackPayload::register);
        modBus.addListener(SaveDocumentPayload::register);
        modBus.addListener(BankTransferPayload::register);
        ModEntities.ENTITIES.register(modBus);
        modBus.addListener(MomoActivatePayload::register);
        modBus.addListener(me.barbieloth.silentwars.industry.WireMode::register);
        modBus.addListener(me.barbieloth.silentwars.industry.WireSync::register);
        NeoForge.EVENT_BUS.addListener(me.barbieloth.silentwars.industry.WireSync::sent);
        NeoForge.EVENT_BUS.addListener(me.barbieloth.silentwars.industry.WireSync::forget);
        modBus.addListener(MomoServiceActionPayload::register);
        modBus.addListener(
                ModEntities::registerAttributes
        );
        modBus.addListener(ApplySealPayload::register);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        modBus.addListener(TowerMapPayload::register);
        NeoForge.EVENT_BUS.register(
                TowerLifecycleHandler.class
        );
        NeoForge.EVENT_BUS.addListener(me.barbieloth.silentwars.chat.CallsignCommand::register);
        NeoForge.EVENT_BUS.register(ChatHandler.class);
        LOGGER.info("Silent Wars loaded");
    }
}
