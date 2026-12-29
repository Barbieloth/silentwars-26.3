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
import me.barbieloth.silentwars.items.AntennaItem;
import me.barbieloth.silentwars.items.ControllerItem;
import me.barbieloth.silentwars.tower.antenna.AntennaType;
import me.barbieloth.silentwars.tower.controller.ControllerTier;
import me.barbieloth.silentwars.items.RadioReceiverItem;
import me.barbieloth.silentwars.items.BroadcastMicrophoneItem;
import me.barbieloth.silentwars.items.CashItem;
import me.barbieloth.silentwars.items.WalletItem;
import me.barbieloth.silentwars.items.BankCardItem;
import me.barbieloth.silentwars.items.MomoKeyItem;

import java.util.List;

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
    public static final DeferredItem<BankCardItem> BANK_CARD =
            ITEMS.registerItem(
                    "bank_card",
                    BankCardItem::new,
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
    public static final DeferredItem<BlockItem> ATM =
            ITEMS.registerSimpleBlockItem(
                    "atm",
                    ModBlocks.ATM
            );
    public static final DeferredItem<BlockItem> RADIO_ANTENNA =
            ITEMS.registerSimpleBlockItem(
                    "radio_antenna",
                    ModBlocks.RADIO_ANTENNA
            );
    public static final DeferredItem<AntennaItem> SECTOR_ANTENNA =
            antenna("sector_antenna", AntennaType.SECTOR);
    public static final DeferredItem<WalletItem> WALLET =
            ITEMS.registerItem(
                    "wallet",
                    WalletItem::new,
                    properties -> properties.stacksTo(1)
            );
    public static final DeferredItem<AntennaItem> RADIO_RELAY_ANTENNA =
            antenna("radio_relay_antenna", AntennaType.RADIO_RELAY);

    public static final DeferredItem<AntennaItem> MASSIVE_MIMO_ANTENNA =
            antenna("massive_mimo_antenna", AntennaType.MASSIVE_MIMO);

    public static final DeferredItem<AntennaItem> OMNIDIRECTIONAL_ANTENNA =
            antenna("omnidirectional_antenna", AntennaType.OMNIDIRECTIONAL);

    public static final DeferredItem<AntennaItem> BROADCAST_ANTENNA =
            antenna("broadcast_antenna", AntennaType.BROADCAST);

    public static final DeferredItem<AntennaItem> SATELLITE_ANTENNA =
            antenna("satellite_antenna", AntennaType.SATELLITE);

    private static DeferredItem<AntennaItem> antenna(
            String name,
            AntennaType type
    ) {
        return ITEMS.registerItem(
                name,
                properties -> new AntennaItem(type, properties),
                properties -> properties.stacksTo(1)
        );
    }

    public static final DeferredItem<ControllerItem> CONTROLLER_BASIC =
            controller("controller_basic", ControllerTier.BASIC);

    public static final DeferredItem<ControllerItem> CONTROLLER_PROFESSIONAL =
            controller("controller_professional", ControllerTier.PROFESSIONAL);

    public static final DeferredItem<ControllerItem> CONTROLLER_ADVANCED =
            controller("controller_advanced", ControllerTier.ADVANCED);

    private static DeferredItem<ControllerItem> controller(
            String name,
            ControllerTier tier
    ) {
        return ITEMS.registerItem(
                name,
                properties -> new ControllerItem(tier, properties),
                properties -> properties.stacksTo(1)
        );
    }

    public static final DeferredItem<BlockItem> TOWER_PLATFORM_4 =
            ITEMS.registerSimpleBlockItem(
                    "tower_platform_4",
                    ModBlocks.TOWER_PLATFORM_4
            );

    public static final DeferredItem<BlockItem> TOWER_PLATFORM_8 =
            ITEMS.registerSimpleBlockItem(
                    "tower_platform_8",
                    ModBlocks.TOWER_PLATFORM_8
            );
    public static final DeferredItem<RadioReceiverItem> RADIO_RECEIVER =

            ITEMS.registerItem(
                    "radio_receiver",
                    RadioReceiverItem::new,
                    properties -> properties.stacksTo(1)
            );

    public static final DeferredItem<BroadcastMicrophoneItem> BROADCAST_MICROPHONE =

            ITEMS.registerItem(
                    "broadcast_microphone",
                    BroadcastMicrophoneItem::new,
                    properties -> properties.stacksTo(1)
            );
    public static final List<DeferredItem<CashItem>> BANKNOTES =
            CashItem.DENOMINATIONS.stream()
                    .map(ModItems::banknote)
                    .toList();

    private static DeferredItem<CashItem> banknote(int value) {

        return ITEMS.registerItem(
                "banknote_" + value,
                properties -> new CashItem(
                        value,
                        properties
                ),
                properties -> properties.stacksTo(64)
        );
    }
    public static final DeferredItem<BlockItem> MOMO_INACTIVE =
            ITEMS.registerSimpleBlockItem(
                    "momo_inactive",
                    ModBlocks.MOMO_INACTIVE,
                    properties -> properties.stacksTo(1)
            );
    public static final DeferredItem<MomoKeyItem> MOMO_KEY =
            ITEMS.registerItem(
                    "momo_key",
                    MomoKeyItem::new,
                    properties -> properties.stacksTo(1)
            );
    public static final DeferredItem<Item> MOMO_BATTERY =
            ITEMS.registerItem(
                    "momo_battery",
                    Item::new,
                    p -> p.stacksTo(1)
            );

    public static final DeferredItem<Item> MOMO_PROCESSOR =
            ITEMS.registerItem(
                    "momo_processor",
                    Item::new,
                    p -> p.stacksTo(1)
            );

    public static final DeferredItem<Item> MOMO_SERVO =
            ITEMS.registerItem(
                    "momo_servo",
                    Item::new,
                    p -> p.stacksTo(1)
            );

    public static final DeferredItem<Item> MOMO_SENSOR =
            ITEMS.registerItem(
                    "momo_sensor",
                    Item::new,
                    p -> p.stacksTo(1)
            );

    public static final DeferredItem<Item> MOMO_POWER_MODULE =
            ITEMS.registerItem(
                    "momo_power_module",
                    Item::new,
                    p -> p.stacksTo(1)
            );
    public static final DeferredItem<Item> MOMO_SERVICE_TOOL =
            ITEMS.registerItem(
                    "momo_service_tool",
                    Item::new,
                    properties -> properties.stacksTo(1)
            );
    public static final DeferredItem<BlockItem>
            MOMO_SERVICE_BED =
            ITEMS.registerSimpleBlockItem(
                    ModBlocks.MOMO_SERVICE_BED
            );
}