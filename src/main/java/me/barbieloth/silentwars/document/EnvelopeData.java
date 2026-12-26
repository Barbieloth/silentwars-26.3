package me.barbieloth.silentwars.document;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public record EnvelopeData(
        EnvelopeState state,
        List<ItemStack> documents
) {
    public static final int SLOT_COUNT = 3;

    public static final Codec<EnvelopeData> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            EnvelopeState.CODEC
                                    .fieldOf("state")
                                    .forGetter(EnvelopeData::state),

                            ItemStack.OPTIONAL_CODEC.listOf()
                                    .fieldOf("documents")
                                    .forGetter(EnvelopeData::documents)
                    ).apply(instance, EnvelopeData::new)
            );

    public EnvelopeData {
        if (documents.size() != SLOT_COUNT) {
            throw new IllegalArgumentException(
                    "Envelope must have exactly three slots"
            );
        }

        documents = documents.stream()
                .map(ItemStack::copy)
                .toList();
    }

    @Override
    public List<ItemStack> documents() {
        return documents.stream()
                .map(ItemStack::copy)
                .toList();
    }

    public static EnvelopeData empty() {
        return new EnvelopeData(
                EnvelopeState.EMPTY,
                List.of(
                        ItemStack.EMPTY,
                        ItemStack.EMPTY,
                        ItemStack.EMPTY
                )
        );
    }

    public boolean hasDocuments() {
        return documents.stream()
                .anyMatch(stack -> !stack.isEmpty());
    }

    public EnvelopeData withDocument(int slot, ItemStack stack) {

        if (state == EnvelopeState.CLOSED ||
                state == EnvelopeState.SEALED) {

            throw new IllegalStateException("Envelope is closed");
        }

        if (state == EnvelopeState.OPENED && !stack.isEmpty()) {
            throw new IllegalStateException(
                    "Opened envelopes only allow extraction"
            );
        }

        if (!stack.isEmpty() && stack.getCount() != 1) {
            throw new IllegalArgumentException(
                    "Only one document per slot"
            );
        }

        var updated = new ArrayList<>(documents);
        updated.set(slot, stack.copy());

        return new EnvelopeData(state, updated);
    }

    public EnvelopeData close() {
        if (state != EnvelopeState.EMPTY || !hasDocuments()) {
            throw new IllegalStateException("Cannot close envelope");
        }

        return new EnvelopeData(EnvelopeState.CLOSED, documents);
    }

    public EnvelopeData open() {
        if (state != EnvelopeState.CLOSED &&
                state != EnvelopeState.SEALED) {

            throw new IllegalStateException("Cannot open envelope");
        }

        return new EnvelopeData(EnvelopeState.OPENED, documents);
    }
}