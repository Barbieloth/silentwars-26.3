package me.barbieloth.silentwars.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import io.netty.buffer.ByteBuf;

import me.barbieloth.silentwars.items.CashItem;

import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record WalletData(List<Integer> counts) {

    public static final int SIZE = 11;

    public static final int CAPACITY = 256;

    public static final WalletData EMPTY =
            new WalletData(
                    Collections.nCopies(SIZE, 0)
            );

    public static final Codec<WalletData> CODEC =
            Codec.intRange(0, CAPACITY)
                    .listOf()
                    .comapFlatMap(
                            counts -> counts.size() == SIZE

                                    ? DataResult.success(
                                    new WalletData(counts)
                            )

                                    : DataResult.error(
                                    () -> "Invalid wallet size"
                            ),

                            WalletData::counts
                    );

    public static final StreamCodec<ByteBuf, WalletData>
            STREAM_CODEC = StreamCodec.of(
            (buffer, data) -> {

                for (int count : data.counts()) {

                    buffer.writeShort(count);
                }
            },

            buffer -> {

                List<Integer> counts =
                        new ArrayList<>();

                for (int i = 0; i < SIZE; i++) {

                    counts.add(
                            buffer.readUnsignedShort()
                    );
                }

                return new WalletData(counts);
            }
    );

    public WalletData {

        counts = List.copyOf(counts);

        if (counts.size() != SIZE

                || counts.stream().anyMatch(
                count -> count < 0
                        || count > CAPACITY
        )) {

            throw new IllegalArgumentException(
                    "Invalid wallet contents"
            );
        }
    }

    public int count(int index) {

        return counts.get(index);
    }

    public WalletData with(int index, int count) {

        List<Integer> updated =
                new ArrayList<>(counts);

        updated.set(index, count);

        return new WalletData(updated);
    }

    public int total() {

        int total = 0;

        for (int i = 0; i < SIZE; i++) {

            total += counts.get(i)
                    * CashItem.DENOMINATIONS.get(i);
        }

        return total;
    }
}