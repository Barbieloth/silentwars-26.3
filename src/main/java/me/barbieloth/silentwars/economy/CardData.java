package me.barbieloth.silentwars.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Locale;

public record CardData(
        String number,
        String owner,
        int expiryMonth,
        String cvv
) {

    public static final Codec<CardData> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(

                            Codec.STRING.fieldOf("number")
                                    .forGetter(CardData::number),

                            Codec.STRING.fieldOf("owner")
                                    .forGetter(CardData::owner),

                            Codec.INT.fieldOf("expiry")
                                    .forGetter(CardData::expiryMonth),

                            Codec.STRING.fieldOf("cvv")
                                    .forGetter(CardData::cvv)

                    ).apply(instance, CardData::new)
            );

    public static final StreamCodec<ByteBuf, CardData>
            STREAM_CODEC = StreamCodec.composite(

            ByteBufCodecs.stringUtf8(16),
            CardData::number,

            ByteBufCodecs.stringUtf8(32),
            CardData::owner,

            ByteBufCodecs.VAR_INT,
            CardData::expiryMonth,

            ByteBufCodecs.stringUtf8(3),
            CardData::cvv,

            CardData::new
    );

    public static int currentMonth() {

        YearMonth date = YearMonth.now(ZoneOffset.UTC);

        return date.getYear() * 12
                + date.getMonthValue() - 1;
    }

    public boolean expired() {

        return currentMonth() > expiryMonth;
    }

    public String formattedNumber() {

        return number.replaceAll(
                "(\\d{4})(?=\\d)",
                "$1 "
        );
    }

    public String formattedExpiry() {

        int month = expiryMonth % 12 + 1;

        int year = expiryMonth / 12 % 100;

        return String.format(
                Locale.ROOT,
                "%02d/%02d",
                month,
                year
        );
    }
}