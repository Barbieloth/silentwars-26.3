package me.barbieloth.silentwars.document;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public record EnvelopeData(
        EnvelopeState state,
        List<ItemStack> documents,
        String imprint,
        int imprintX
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
                                    .forGetter(EnvelopeData::documents),

                            Codec.STRING
                                    .optionalFieldOf(
                                            "imprint",
                                            StampPattern.EMPTY
                                    )
                                    .forGetter(EnvelopeData::imprint),

                            Codec.intRange(
                                            EnvelopeImprintGeometry.MIN_X,
                                            EnvelopeImprintGeometry.MAX_X
                                    )
                                    .optionalFieldOf(
                                            "imprint_x",
                                            EnvelopeImprintGeometry.DEFAULT_X
                                    )
                                    .forGetter(EnvelopeData::imprintX)

                    ).apply(instance, EnvelopeData::new)
            );

    public EnvelopeData {

        if (documents.size() != SLOT_COUNT) {
            throw new IllegalArgumentException(
                    "Envelope must have exactly three slots"
            );
        }

        if (!StampPattern.isValid(imprint)) {
            throw new IllegalArgumentException("Invalid imprint");
        }

        if (!EnvelopeImprintGeometry.isValidX(imprintX)) {
            throw new IllegalArgumentException("Invalid imprint position");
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
                ),
                StampPattern.EMPTY,
                EnvelopeImprintGeometry.DEFAULT_X
        );
    }

    public boolean hasDocuments() {

        return documents.stream()
                .anyMatch(stack -> !stack.isEmpty());
    }

    public boolean hasImprint() {
        return !StampPattern.isEmpty(imprint);
    }

    public EnvelopeData withImprint(String pattern, int x) {

        if (state != EnvelopeState.CLOSED || hasImprint()) {
            throw new IllegalStateException("Cannot apply imprint");
        }

        if (!StampPattern.isValid(pattern)
                || StampPattern.isEmpty(pattern)
                || !EnvelopeImprintGeometry.isValidX(x)) {

            throw new IllegalArgumentException("Invalid imprint");
        }

        return new EnvelopeData(
                state,
                documents,
                pattern,
                x
        );
    }

    public EnvelopeData withDocument(int slot, ItemStack stack) {

        if (state == EnvelopeState.CLOSED
                || state == EnvelopeState.SEALED) {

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

        return new EnvelopeData(
                state,
                updated,
                imprint,
                imprintX
        );
    }

    public EnvelopeData close() {

        if (state != EnvelopeState.EMPTY || !hasDocuments()) {
            throw new IllegalStateException("Cannot close envelope");
        }

        return new EnvelopeData(
                EnvelopeState.CLOSED,
                documents,
                imprint,
                imprintX
        );
    }

    public EnvelopeData open() {

        if (state != EnvelopeState.CLOSED
                && state != EnvelopeState.SEALED) {

            throw new IllegalStateException("Cannot open envelope");
        }

        return new EnvelopeData(
                EnvelopeState.OPENED,
                documents,
                imprint,
                imprintX
        );
    }
}