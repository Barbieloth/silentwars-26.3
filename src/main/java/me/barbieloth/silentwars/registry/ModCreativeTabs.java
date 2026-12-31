package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import me.barbieloth.silentwars.momo.hardware.MomoPart;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(
                    Registries.CREATIVE_MODE_TAB,
                    SilentWars.MODID
            );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> INDUSTRY =
            TABS.register("industry", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.silentwars.industry"))
                    .icon(() -> new ItemStack(me.barbieloth.silentwars.industry.Industry.item("coil")))
                    .displayItems((parameters, output) -> me.barbieloth.silentwars.industry.Industry.display(output))
                    .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SILENT_WARS_TAB =
            TABS.register("silent_wars_tab", () -> CreativeModeTab.builder()

                    .title(Component.translatable("itemGroup.silentwars"))

                    .icon(() -> new ItemStack(ModItems.TRANSCEIVER.get()))

                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.TRANSCEIVER.get());
                        output.accept(ModItems.TRANSCEIVER_PRO.get());
                        output.accept(ModItems.TRANSCEIVER_MILITARY.get());
                        output.accept(ModItems.DOCUMENT.get());
                        output.accept(ModItems.ENVELOPE.get());
                        output.accept(ModItems.STAMP.get());
                        output.accept(ModItems.SEAL_PACK.get());
                        output.accept(ModItems.RADIO_MAST.get());
                        output.accept(ModItems.TOWER_PLATFORM_4.get());
                        output.accept(ModItems.TOWER_PLATFORM_8.get());
                        output.accept(ModItems.MOMO_INACTIVE.get());
                        output.accept(ModItems.SECTOR_ANTENNA.get());
                        output.accept(ModItems.RADIO_RELAY_ANTENNA.get());
                        output.accept(ModItems.MASSIVE_MIMO_ANTENNA.get());
                        output.accept(ModItems.OMNIDIRECTIONAL_ANTENNA.get());
                        output.accept(ModItems.BROADCAST_ANTENNA.get());
                        output.accept(ModItems.SATELLITE_ANTENNA.get());
                        output.accept(ModItems.MOMO_KEY.get());

                        output.accept(ModItems.CONTROLLER_BASIC.get());
                        output.accept(ModItems.CONTROLLER_PROFESSIONAL.get());
                        output.accept(ModItems.CONTROLLER_ADVANCED.get());

                        output.accept(ModItems.RADIO_RECEIVER.get());

                        output.accept(ModItems.BROADCAST_MICROPHONE.get());
                        ModItems.BANKNOTES.forEach(
                                note -> output.accept(note.get())
                        );
                        output.accept(ModItems.MOMO_SERVICE_TOOL.get());
                        output.accept(ModItems.WALLET.get());
                        output.accept(ModItems.BANK_CARD.get());
                        output.accept(ModItems.ATM.get());

                        output.accept(ModItems.MOMO_SERVICE_BED.get());
                        output.accept(ModItems.MOMO_CHARGER.get());
                        output.accept(ModItems.MOMO_COMPUTE_NODE.get());

                        for (MomoGeneration tier : MomoGeneration.values()) {

                            for (MomoPart part : MomoPart.values()) {

                                // Both servo positions use the same item.
                                if (part != MomoPart.LEFT_LEG) {

                                    output.accept(part.createStack(tier, 0));
                                }
                            }
                        }





                    })

                    .build()
            );
}
