package me.barbieloth.silentwars.industry;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import me.barbieloth.silentwars.registry.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public record WireProfile(int sag, int gauge) {
    public static final WireProfile DEFAULT = new WireProfile(1, 1);
    public static final Codec<WireProfile> CODEC = Codec.intRange(0, 8)
            .xmap(WireProfile::decode, WireProfile::index);
    public static final StreamCodec<ByteBuf, WireProfile> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(WireProfile::decode, WireProfile::index);

    public WireProfile {
        if (sag < 0 || sag > 2 || gauge < 0 || gauge > 2) {
            throw new IllegalArgumentException("Invalid aerial wire settings");
        }
    }

    private static WireProfile decode(int index) {
        return new WireProfile(index / 3, index % 3);
    }

    private int index() {
        return sag * 3 + gauge;
    }

    public static WireProfile of(ItemStack spool) {
        return spool.getOrDefault(ModComponents.WIRE_PROFILE.get(), DEFAULT);
    }

    WireProfile next(boolean changeGauge) {
        return changeGauge ? new WireProfile(sag, (gauge + 1) % 3) : new WireProfile((sag + 1) % 3, gauge);
    }

    Component description() {
        return Component.translatable("grid.silentwars.profile",
                Component.translatable("grid.silentwars.sag_" + sag),
                Component.translatable("grid.silentwars.gauge_" + gauge));
    }

    // Dimensionless half-span H/(2a) for level terminals.
    double bend() {
        return switch (sag) {
            case 0 -> 0.18;
            case 1 -> 0.42;
            default -> 0.72;
        };
    }

    public double radius() {
        return switch (gauge) {
            case 0 -> 0.025;
            case 1 -> 0.043;
            default -> 0.068;
        };
    }
}
