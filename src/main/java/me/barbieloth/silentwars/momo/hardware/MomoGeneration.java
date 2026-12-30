package me.barbieloth.silentwars.momo.hardware;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum MomoGeneration {

    MK_I(1, "Mk I", 100, 100, 100, 0),
    MK_II(2, "Mk II", 125, 75, 80, 3),
    MK_III(3, "Mk III", 150, 50, 60, 6);

    public static final Codec<MomoGeneration> CODEC =
            Codec.intRange(1, 3).xmap(MomoGeneration::fromId, tier -> tier.id);

    public static final StreamCodec<ByteBuf, MomoGeneration> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(MomoGeneration::fromId, tier -> tier.id);

    private final int id;
    public final String label;
    public final int performance;
    public final int operatingWear;
    public final int damageWear;
    public final int powerSaving;

    MomoGeneration(int id, String label, int performance, int operatingWear,
                   int damageWear, int powerSaving) {

        this.id = id;
        this.label = label;
        this.performance = performance;
        this.operatingWear = operatingWear;
        this.damageWear = damageWear;
        this.powerSaving = powerSaving;
    }

    private static MomoGeneration fromId(int id) {

        return switch (id) {
            case 1 -> MK_I;
            case 2 -> MK_II;
            case 3 -> MK_III;
            default -> throw new IllegalArgumentException("Invalid Momo generation " + id);
        };
    }

    public double multiplier() {

        return performance / 100.0;
    }

    public int batteryCapacity(int wear) {

        return (int) Math.round(MomoWear.BASE_CAPACITY * multiplier() * MomoWear.efficiency(wear));
    }
}
