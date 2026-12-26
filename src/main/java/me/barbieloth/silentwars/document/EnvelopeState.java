package me.barbieloth.silentwars.document;

import com.mojang.serialization.Codec;

public enum EnvelopeState {
    EMPTY(0),
    CLOSED(1),
    SEALED(2),
    OPENED(3);

    public static final Codec<EnvelopeState> CODEC =
            Codec.intRange(0, 3)
                    .xmap(id -> values()[id], EnvelopeState::id);

    private final int id;

    EnvelopeState(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }
}