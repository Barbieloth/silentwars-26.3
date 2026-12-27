package me.barbieloth.silentwars.signal;

import me.barbieloth.silentwars.items.TransceiverItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import me.barbieloth.silentwars.service.RadioEnvironmentService;
import net.minecraft.world.phys.Vec3;
import java.util.concurrent.ThreadLocalRandom;
import me.barbieloth.silentwars.config.ServerConfig;

public class Signal {
    private static final String[] NOISE = {"#", "%", "*", "~", "-", "?", "&", "@", "=", ".", "░", "▒"};
    private static final String[] HISS = {" *кшш* ", " *пшш* ", " ..хрр.. ", " *треск* "};

    public static boolean inRange(ServerPlayer from, ServerPlayer to, double range) {
        return from.level() == to.level() && from.distanceToSqr(to) <= range * range;
    }
    public static double voiceRange() {

        return ServerConfig.value(
                ServerConfig.LOCAL_CHAT_RANGE
        );
    }
    public static double reach(ItemStack stack) {

        if (!(stack.getItem()
                instanceof TransceiverItem radio)) {

            return 0;
        }

        int antenna = Math.clamp(
                TransceiverItem.getAntenna(stack),
                0,
                2
        );

        double multiplier = switch (antenna) {

            case 0 -> ServerConfig.value(
                    ServerConfig.ANTENNA_RETRACTED
            );

            case 1 -> ServerConfig.value(
                    ServerConfig.ANTENNA_HALF
            );

            default -> ServerConfig.value(
                    ServerConfig.ANTENNA_FULL
            );
        };

        return radio.tier().getRange()
                * multiplier;
    }
    public static double anyReach(ServerPlayer player) {
        double best = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            best = Math.max(best, reach(player.getInventory().getItem(i)));
        }
        return best;
    }
    public static ItemStack heldRadio(ServerPlayer player) {
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getItem() instanceof TransceiverItem) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static double receiverReach(ServerPlayer player, int frequency) {
        double best = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof TransceiverItem radio && radio.getFrequency(stack) == frequency) {
                best = Math.max(best, reach(stack));
            }
        }
        return best;
    }

    public static double quality(
            ServerPlayer from,
            ServerPlayer to,
            double range
    ) {

        if (from.level() != to.level()
                || range <= 0) {

            return 0;
        }

        if (from == to) {
            return 1.0;
        }

        Vec3 origin = new Vec3(
                from.getX(),
                from.getEyeY(),
                from.getZ()
        );

        Vec3 target = new Vec3(
                to.getX(),
                to.getEyeY(),
                to.getZ()
        );

        return RadioEnvironmentService.quality(
                from.level(),
                origin,
                target,
                range
        );
    }

    public static double quality(
            double distance,
            double range
    ) {

        if (range <= 0) {
            return 0;
        }

        double clearPart = ServerConfig.value(
                ServerConfig.CLEAR_SIGNAL_PART
        );

        double ratio = distance / range;

        return Math.clamp(
                (1 - ratio) / (1 - clearPart),
                0.0,
                1.0
        );
    }

    public static String bars(double quality) {
        int full = Math.min(4, (int) (quality * 4) + 1);
        return "▮".repeat(full) + "▯".repeat(4 - full);
    }

    public static String distort(String text, double quality) {
        if (quality >= 0.75) return text;
        double lossChance = (0.75 - quality) / 0.75 * 0.75;
        var random = ThreadLocalRandom.current();
        var result = new StringBuilder();
        text.codePoints().forEach(c -> {
            if (c == ' ' && quality < 0.25 && random.nextDouble() < 0.5) {
                result.append(HISS[random.nextInt(HISS.length)]);
            } else if (c != ' ' && random.nextDouble() < lossChance) {
                result.append(NOISE[random.nextInt(NOISE.length)]);
            } else {
                result.appendCodePoint(c);
            }
        });
        if (quality < 0.25) result.insert(0, HISS[random.nextInt(HISS.length)].stripLeading());
        return result.toString();
    }
}