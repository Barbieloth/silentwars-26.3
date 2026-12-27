package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.items.DocumentItem;
import me.barbieloth.silentwars.items.RadioTier;
import me.barbieloth.silentwars.items.TransceiverItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import me.barbieloth.silentwars.items.EnvelopeItem;
import me.barbieloth.silentwars.items.StampItem;
import me.barbieloth.silentwars.items.SealItem;
import me.barbieloth.silentwars.items.SealPackItem;
import net.minecraft.world.item.BlockItem;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SilentWars.MODID);

    public static final DeferredItem<TransceiverItem> TRANSCEIVER = radio("transceiver", RadioTier.SIMPLE);
    public static final DeferredItem<TransceiverItem> TRANSCEIVER_PRO = radio("transceiver_pro", RadioTier.PRO);
    public static final DeferredItem<TransceiverItem> TRANSCEIVER_MILITARY = radio("transceiver_military", RadioTier.MILITARY);
    private static DeferredItem<TransceiverItem> radio(String name, RadioTier tier) {
        return ITEMS.registerItem(name, props -> new TransceiverItem(tier, props), p -> p.stacksTo(1));
    }

    public static final DeferredItem<DocumentItem> DOCUMENT = ITEMS.registerItem("document", DocumentItem::new, properties -> properties.stacksTo(1));
    public static final DeferredItem<EnvelopeItem> ENVELOPE =
            ITEMS.registerItem(
                    "envelope",
                    EnvelopeItem::new,
                    properties -> properties.stacksTo(1)
            );
    public static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(TRANSCEIVER.get());
            event.accept(TRANSCEIVER_PRO.get());
            event.accept(TRANSCEIVER_MILITARY.get());
        }
    }
    public static final DeferredItem<SealItem> SEAL =
            ITEMS.registerItem(
                    "seal",
                    SealItem::new,
                    properties -> properties.stacksTo(1)
            );

    public static final DeferredItem<SealPackItem> SEAL_PACK =
            ITEMS.registerItem(
                    "seal_pack",
                    SealPackItem::new,
                    properties -> properties.stacksTo(1)
            );
    public static final DeferredItem<StampItem> STAMP =
            ITEMS.registerItem(
                    "stamp",
                    StampItem::new,
                    properties -> properties.stacksTo(1)
            );
    public static final DeferredItem<BlockItem> RADIO_MAST =
            ITEMS.registerSimpleBlockItem(
                    "radio_mast",
                    ModBlocks.RADIO_MAST
            );

    public static final DeferredItem<BlockItem> RADIO_ANTENNA =
            ITEMS.registerSimpleBlockItem(
                    "radio_antenna",
                    ModBlocks.RADIO_ANTENNA
            );
}