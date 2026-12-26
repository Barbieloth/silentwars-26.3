package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.document.EnvelopeData;
import me.barbieloth.silentwars.document.EnvelopeStorage;
import me.barbieloth.silentwars.menu.EnvelopeMenu;
import me.barbieloth.silentwars.registry.ModComponents;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.tooltip.StampTooltip;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import java.util.Optional;
import java.util.UUID;
import me.barbieloth.silentwars.document.EnvelopeSeal;
import me.barbieloth.silentwars.document.EnvelopeState;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class EnvelopeItem extends Item {

    public EnvelopeItem(Properties properties) {
        super(properties);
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

        if (player instanceof ServerPlayer serverPlayer) {

            ItemStack stack = player.getItemInHand(hand);

            EnvelopeStorage storage = EnvelopeStorage.get(
                    serverPlayer.level().getServer()
            );

            UUID id = stack.get(ModComponents.ENVELOPE_ID.get());

            if (id == null) {

                id = storage.create();

                stack.set(
                        ModComponents.ENVELOPE_ID.get(),
                        id
                );
            }

            EnvelopeData data = storage.find(id);

            if (data == null) {

                player.sendOverlayMessage(
                        Component.translatable(
                                "message.silentwars.envelope_missing"
                        )
                );

                return InteractionResult.SUCCESS;
            }
            if (data.state() == EnvelopeState.OPENED
                    && !data.hasImprint()
                    && !data.hasSeal()) {

                EnvelopeData restored = new EnvelopeData(
                        EnvelopeState.EMPTY,
                        data.documents(),
                        data.imprint(),
                        data.imprintX(),
                        data.seal()
                );

                if (storage.replace(id, data, restored)) {
                    data = restored;
                }
            }
            syncEnvelope(stack, data);

            EnvelopeMenu.open(serverPlayer);
        }

        return InteractionResult.SUCCESS;
    }
    @Override
    public Optional<TooltipComponent> getTooltipImage(
            ItemStack stack
    ) {
        if (stack.getOrDefault(
                ModComponents.ENVELOPE_STATE.get(),
                0
        ) == EnvelopeState.OPENED.id()) {

            return Optional.empty();
        }
        String imprint = stack.getOrDefault(
                ModComponents.ENVELOPE_IMPRINT.get(),
                StampPattern.EMPTY
        );

        if (!StampPattern.isValid(imprint)
                || StampPattern.isEmpty(imprint)) {

            return Optional.empty();
        }

        return Optional.of(new StampTooltip(imprint));
    }
    public static void syncEnvelope(
            ItemStack stack,
            EnvelopeData data
    ) {

        stack.set(
                ModComponents.ENVELOPE_STATE.get(),
                data.state().id()
        );

        if (data.hasImprint()) {

            stack.set(
                    ModComponents.ENVELOPE_IMPRINT.get(),
                    data.imprint()
            );

            stack.set(
                    ModComponents.ENVELOPE_IMPRINT_X.get(),
                    data.imprintX()
            );

        } else {

            stack.remove(ModComponents.ENVELOPE_IMPRINT.get());
            stack.remove(ModComponents.ENVELOPE_IMPRINT_X.get());
        }

        if (data.hasSeal()) {

            stack.set(
                    ModComponents.ENVELOPE_SEAL.get(),
                    data.seal().orElseThrow()
            );

        } else {

            stack.remove(
                    ModComponents.ENVELOPE_SEAL.get()
            );
        }
    }
    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        EnvelopeSeal seal = stack.get(
                ModComponents.ENVELOPE_SEAL.get()
        );

        if (seal == null) {
            return;
        }

        tooltip.accept(
                Component.literal(seal.name())
                        .withStyle(ChatFormatting.GRAY)
        );

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.seal_number",
                        SealItem.formatNumber(seal.number())
                ).withStyle(ChatFormatting.GOLD)
        );

        int state = stack.getOrDefault(
                ModComponents.ENVELOPE_STATE.get(),
                0
        );

        boolean opened = state == EnvelopeState.OPENED.id();

        tooltip.accept(
                Component.translatable(
                        opened
                                ? "tooltip.silentwars.envelope_seal_broken"
                                : "tooltip.silentwars.envelope_seal_intact"
                ).withStyle(
                        opened
                                ? ChatFormatting.RED
                                : ChatFormatting.GREEN
                )
        );
    }
}