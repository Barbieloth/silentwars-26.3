package me.barbieloth.silentwars.items;

import me.barbieloth.silentwars.momo.MomoIdentity;
import me.barbieloth.silentwars.momo.MomoKeyData;
import me.barbieloth.silentwars.momo.MomoWork;
import me.barbieloth.silentwars.menu.MomoRemoteMenu;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import me.barbieloth.silentwars.registry.ModComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Locale;
import java.util.function.Consumer;

public class MomoKeyItem extends Item {

    public MomoKeyItem(Properties properties) {
        super(properties);
    }

    public static MomoKeyData getData(ItemStack stack) {

        return stack.get(
                ModComponents.MOMO_KEY_DATA.get()
        );
    }

    public static boolean isBlank(ItemStack stack) {

        return stack.getItem() instanceof MomoKeyItem
                && stack.getCount() == 1
                && getData(stack) == null;
    }

    public static boolean bind(
            ItemStack stack,
            MomoIdentity identity
    ) {

        if (!isBlank(stack) || identity == null) {
            return false;
        }

        stack.set(
                ModComponents.MOMO_KEY_DATA.get(),
                new MomoKeyData(
                        identity.androidId(),
                        identity.keyId()
                )
        );

        return true;
    }

    public static boolean matches(
            ItemStack stack,
            MomoIdentity identity
    ) {

        if (!(stack.getItem() instanceof MomoKeyItem)
                || stack.getCount() != 1
                || identity == null) {
            return false;
        }

        MomoKeyData data = getData(stack);

        return data != null
                && data.androidId().equals(identity.androidId())
                && data.keyId().equals(identity.keyId());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || getData(player.getMainHandItem()) == null
                || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer owner) {
            MomoRemoteMenu.open(owner);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {

        var player = context.getPlayer();
        var key = context.getItemInHand();
        if (player == null || !player.isShiftKeyDown() || getData(key) == null) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer owner) {
            var pos = context.getClickedPos();
            if (!pos.closerToCenterThan(owner.position(), 8)
                    || MomoWork.equipment(owner.level(), pos, owner) == null) {
                owner.sendOverlayMessage(Component.translatable("message.silentwars.work_unavailable"));
                return InteractionResult.FAIL;
            }
            key.set(ModComponents.MOMO_TARGET.get(), new GlobalPos(owner.level().dimension(), pos.immutable()));
            owner.getInventory().setChanged();
            owner.sendOverlayMessage(Component.translatable("label.silentwars.work_target", pos.toShortString()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {

        MomoKeyData data = getData(stack);

        if (data == null) {

            tooltip.accept(
                    Component.translatable(
                            "tooltip.silentwars.momo_key_blank"
                    ).withStyle(ChatFormatting.YELLOW)
            );

            return;
        }

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.momo_key_bound"
                ).withStyle(ChatFormatting.GREEN)
        );

        tooltip.accept(Component.translatable("tooltip.silentwars.work_mark").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.silentwars.momo_remote").withStyle(ChatFormatting.AQUA));
        var mark = stack.get(ModComponents.MOMO_TARGET.get());
        if (mark != null) {
            tooltip.accept(Component.translatable("label.silentwars.work_target",
                    mark.pos().toShortString()).withStyle(ChatFormatting.AQUA));
        }

        String serial = data.androidId()
                .toString()
                .substring(0, 8)
                .toUpperCase(Locale.ROOT);

        tooltip.accept(
                Component.translatable(
                        "tooltip.silentwars.momo_key_serial",
                        serial
                ).withStyle(ChatFormatting.GRAY)
        );
    }
    public static boolean rekey(
            ItemStack stack,
            MomoIdentity previous,
            MomoIdentity replacement
    ) {

        if (!matches(stack, previous)
                || replacement == null
                || !previous.androidId().equals(
                replacement.androidId()
        )) {
            return false;
        }

        stack.remove(ModComponents.MOMO_TARGET.get());
        stack.set(
                ModComponents.MOMO_KEY_DATA.get(),
                new MomoKeyData(
                        replacement.androidId(),
                        replacement.keyId()
                )
        );

        return true;
    }
}
