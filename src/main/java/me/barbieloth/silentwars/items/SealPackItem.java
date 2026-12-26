package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.document.SealBatch;
import me.barbieloth.silentwars.document.SealStorage;
import me.barbieloth.silentwars.menu.SealPackEditorMenu;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.UUID;
import java.util.function.Consumer;

public class SealPackItem extends Item {

    public SealPackItem(Properties properties) {
        super(properties);
    }

    public static boolean isNamed(ItemStack stack) {

        return stack.has(
                ModComponents.SEAL_BATCH_ID.get()
        );
    }

    public static void syncPack(
            ItemStack stack,
            UUID id,
            SealBatch batch
    ) {

        stack.set(
                ModComponents.SEAL_BATCH_ID.get(),
                id
        );

        stack.set(
                ModComponents.SEAL_NAME.get(),
                batch.name()
        );

        stack.set(
                ModComponents.SEAL_REMAINING.get(),
                batch.remaining()
        );
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {

        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack pack = player.getItemInHand(hand);

        if (!isNamed(pack)) {

            SealPackEditorMenu.open(serverPlayer);

            return InteractionResult.SUCCESS;
        }

        UUID id = pack.get(
                ModComponents.SEAL_BATCH_ID.get()
        );

        SealStorage storage = SealStorage.get(
                serverPlayer.level().getServer()
        );

        SealBatch batch = storage.find(id);

        if (batch == null) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.seal_pack_invalid"
                    )
            );

            return InteractionResult.SUCCESS;
        }

        syncPack(pack, id, batch);

        if (batch.isEmpty()) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.seal_pack_empty"
                    )
            );

            return InteractionResult.SUCCESS;
        }

        Inventory inventory = player.getInventory();

        int freeSlot = inventory.getFreeSlot();

        if (freeSlot == -1) {

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.inventory_full"
                    )
            );

            return InteractionResult.SUCCESS;
        }

        int number = storage.issue(id);

        if (number == -1) {
            return InteractionResult.SUCCESS;
        }

        ItemStack seal = new ItemStack(
                ModItems.SEAL.get()
        );

        seal.set(
                ModComponents.SEAL_BATCH_ID.get(),
                id
        );

        seal.set(
                ModComponents.SEAL_NAME.get(),
                batch.name()
        );

        seal.set(
                ModComponents.SEAL_NUMBER.get(),
                number
        );

        inventory.setItem(freeSlot, seal);

        syncPack(
                pack,
                id,
                storage.find(id)
        );

        inventory.setChanged();

        player.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.seal_received",
                        SealItem.formatNumber(number)
                )
        );

        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        if (!isNamed(stack)) {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.seal_pack_unnamed"
                    ).withStyle(ChatFormatting.GRAY)
            );

        } else {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.seal_pack_name",
                            stack.getOrDefault(
                                    ModComponents.SEAL_NAME.get(),
                                    ""
                            )
                    ).withStyle(ChatFormatting.WHITE)
            );
        }

        int remaining = stack.getOrDefault(
                ModComponents.SEAL_REMAINING.get(),
                SealBatch.CAPACITY
        );

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.seal_remaining",
                        remaining,
                        SealBatch.CAPACITY
                ).withStyle(
                        remaining > 0
                                ? ChatFormatting.GREEN
                                : ChatFormatting.RED
                )
        );

        if (isNamed(stack)) {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.seal_pack_locked"
                    ).withStyle(ChatFormatting.DARK_GRAY)
            );
        }
    }
}