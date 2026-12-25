package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.items.TransceiverItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SilentWars.MODID);

    public static final DeferredItem<TransceiverItem> TRANSCEIVER =
            ITEMS.registerItem("transceiver", TransceiverItem::new, p -> p.stacksTo(1));

    public static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(TRANSCEIVER.get());
        }
    }
}