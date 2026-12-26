package me.barbieloth.silentwars.document;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record SealBatch(
        String name,
        int firstNumber,
        int issued
) {

    public static final int CAPACITY = 16;
    public static final int MAX_NAME_LENGTH = 24;

    public static final Codec<SealBatch> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.STRING
                                    .fieldOf("name")
                                    .forGetter(SealBatch::name),

                            Codec.intRange(
                                            1,
                                            Integer.MAX_VALUE - CAPACITY + 1
                                    )
                                    .fieldOf("first_number")
                                    .forGetter(SealBatch::firstNumber),

                            Codec.intRange(0, CAPACITY)
                                    .fieldOf("issued")
                                    .forGetter(SealBatch::issued)

                    ).apply(instance, SealBatch::new)
            );

    public static boolean isValidName(String name) {

        return name != null
                && !name.isBlank()
                && name.length() <= MAX_NAME_LENGTH
                && name.codePoints().noneMatch(
                c -> Character.isISOControl(c) || c == '§'
        );
    }

    public int remaining() {
        return CAPACITY - issued;
    }

    public boolean isEmpty() {
        return issued >= CAPACITY;
    }

    public int nextNumber() {

        if (isEmpty()) {
            throw new IllegalStateException("Seal pack is empty");
        }

        return firstNumber + issued;
    }

    public SealBatch issue() {

        if (isEmpty()) {
            throw new IllegalStateException("Seal pack is empty");
        }

        return new SealBatch(
                name,
                firstNumber,
                issued + 1
        );
    }
}