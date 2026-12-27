package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;
import me.barbieloth.silentwars.blocks.TowerPlatformBlock;
import me.barbieloth.silentwars.registry.ModComponents;
import me.barbieloth.silentwars.service.BroadcastService;
import me.barbieloth.silentwars.signal.FmBand;
import me.barbieloth.silentwars.tower.antenna.AntennaConfiguration;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class BroadcastMicrophoneItem extends Item {

    public BroadcastMicrophoneItem(
            Properties properties
    ) {

        super(properties);
    }

    @Override
    public InteractionResult useOn(
            UseOnContext context
    ) {

        return bind(
                context.getLevel(),
                context.getPlayer(),
                context.getItemInHand(),
                context.getClickedPos()
        );
    }

    public InteractionResult bind(
            Level level,
            Player player,
            ItemStack stack,
            BlockPos pos
    ) {

        if (!(level.getBlockState(pos).getBlock()
                instanceof TowerPlatformBlock)) {

            return InteractionResult.PASS;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {

            return InteractionResult.SUCCESS;
        }

        if (!(level.getBlockEntity(pos)
                instanceof TowerPlatformBlockEntity platform)) {

            return InteractionResult.SUCCESS;
        }

        GlobalPos location = new GlobalPos(
                serverPlayer.level().dimension(),
                pos.immutable()
        );

        GlobalPos previous = stack.get(
                ModComponents.BROADCAST_TOWER.get()
        );

        int previousSlot =
                location.equals(previous)

                        ? stack.getOrDefault(
                        ModComponents.BROADCAST_PORT.get(),
                        -1
                )

                        : -1;

        int capacity = platform.getAntennaSlots();

        for (int i = 1; i <= capacity; i++) {

            int slot = Math.floorMod(
                    previousSlot + i,
                    capacity
            );

            AntennaConfiguration configuration =
                    BroadcastService.getBroadcastPort(
                            platform,
                            slot
                    );

            if (configuration == null) {
                continue;
            }

            stack.set(
                    ModComponents.BROADCAST_TOWER.get(),
                    location
            );

            stack.set(
                    ModComponents.BROADCAST_PORT.get(),
                    slot
            );

            player.sendOverlayMessage(
                    Component.translatable(
                            "message.silentwars.microphone_bound",
                            slot + 1,
                            FmBand.formatHz(
                                    configuration.frequencyHz()
                            )
                    )
            );

            return InteractionResult.SUCCESS;
        }

        player.sendOverlayMessage(
                Component.translatable(
                        "message.silentwars.no_broadcast_port"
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

        GlobalPos location = stack.get(
                ModComponents.BROADCAST_TOWER.get()
        );

        if (location == null) {

            tooltip.accept(
                    Component.translatable(
                            "message.silentwars.microphone_unbound"
                    ).withStyle(ChatFormatting.GRAY)
            );

            return;
        }

        BlockPos pos = location.pos();

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.broadcast_tower",
                        pos.getX(),
                        pos.getY(),
                        pos.getZ()
                ).withStyle(ChatFormatting.AQUA)
        );

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.broadcast_port",
                        stack.getOrDefault(
                                ModComponents.BROADCAST_PORT.get(),
                                -1
                        ) + 1
                ).withStyle(ChatFormatting.GRAY)
        );
    }
}