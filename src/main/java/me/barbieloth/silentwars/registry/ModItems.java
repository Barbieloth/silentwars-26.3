package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.items.RadioTier;
import me.barbieloth.silentwars.items.TransceiverItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SilentWars.MODID);

    public static final DeferredItem<TransceiverItem> TRANSCEIVER = radio("transceiver", RadioTier.SIMPLE);
    public static final DeferredItem<TransceiverItem> TRANSCEIVER_PRO = radio("transceiver_pro", RadioTier.PRO);
    public static final DeferredItem<TransceiverItem> TRANSCEIVER_MILITARY =
            radio("transceiver_military", RadioTier.MILITARY);

    private static DeferredItem<TransceiverItem> radio(String name, RadioTier tier) {
        return ITEMS.registerItem(name, props -> new TransceiverItem(tier, props), p -> p.stacksTo(1));
    }

    public static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(TRANSCEIVER.get());
            event.accept(TRANSCEIVER_PRO.get());
            event.accept(TRANSCEIVER_MILITARY.get());
        }
    }
}