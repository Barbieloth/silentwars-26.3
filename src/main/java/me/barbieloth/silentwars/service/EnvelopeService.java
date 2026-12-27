package me.barbieloth.silentwars.service;

import me.barbieloth.silentwars.document.*;
import me.barbieloth.silentwars.items.SealItem;
import me.barbieloth.silentwars.items.StampItem;
import me.barbieloth.silentwars.registry.ModItems;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

public final class EnvelopeService {

    private final EnvelopeStorage storage;
    private final SealStorage sealStorage;

    private EnvelopeService(
            EnvelopeStorage storage,
            SealStorage sealStorage
    ) {
        this.storage = storage;
        this.sealStorage = sealStorage;
    }

    public static EnvelopeService get(MinecraftServer server) {
        return new EnvelopeService(
                EnvelopeStorage.get(server),
                SealStorage.get(server)
        );
    }

    public EnvelopeData find(UUID id) {
        return storage.find(id);
    }

    public boolean isCurrent(
            UUID id,
            EnvelopeData expected
    ) {
        return expected != null
                && storage.find(id) == expected;
    }

    private EnvelopeData commit(
            UUID id,
            EnvelopeData expected,
            EnvelopeData updated
    ) {
        return storage.replace(id, expected, updated)
                ? updated
                : null;
    }

    public EnvelopeData saveDocuments(
            UUID id,
            EnvelopeData expected,
            List<ItemStack> documents
    ) {
        if (!isCurrent(id, expected)
                || documents.size() != EnvelopeData.SLOT_COUNT) {
            return null;
        }

        if (expected.state() != EnvelopeState.EMPTY
                && expected.state() != EnvelopeState.OPENED) {
            return null;
        }

        List<ItemStack> previous = expected.documents();

        for (int i = 0; i < documents.size(); i++) {

            ItemStack stack = documents.get(i);

            if (stack.isEmpty()) {
                continue;
            }

            if (!stack.is(ModItems.DOCUMENT.get())
                    || stack.getCount() != 1) {
                return null;
            }

            if (expected.state() == EnvelopeState.OPENED
                    && !ItemStack.matches(
                    stack,
                    previous.get(i)
            )) {
                return null;
            }
        }

        EnvelopeData updated = new EnvelopeData(
                expected.state(),
                documents,
                expected.imprint(),
                expected.imprintX(),
                expected.seal()
        );

        return commit(id, expected, updated);
    }

    public EnvelopeData close(
            UUID id,
            EnvelopeData expected
    ) {
        if (!isCurrent(id, expected)
                || expected.state() != EnvelopeState.EMPTY
                || !expected.hasDocuments()) {
            return null;
        }

        return commit(
                id,
                expected,
                expected.close()
        );
    }

    public EnvelopeData open(
            UUID id,
            EnvelopeData expected
    ) {
        if (!isCurrent(id, expected)) {
            return null;
        }

        if (expected.state() != EnvelopeState.CLOSED
                && expected.state() != EnvelopeState.SEALED) {
            return null;
        }

        return commit(
                id,
                expected,
                expected.open()
        );
    }

    public static boolean canApplyStamp(
            EnvelopeState state,
            boolean hasImprint,
            ItemStack stamp
    ) {
        return state == EnvelopeState.CLOSED
                && !hasImprint
                && stamp.getItem() instanceof StampItem
                && StampItem.hasPattern(stamp);
    }

    public EnvelopeData applyStamp(
            UUID id,
            EnvelopeData expected,
            ItemStack stamp,
            int x,
            int y
    ) {
        if (!isCurrent(id, expected)
                || !canApplyStamp(
                expected.state(),
                expected.hasImprint(),
                stamp
        )
                || !EnvelopeImprintGeometry.canPlace(x, y)) {
            return null;
        }

        EnvelopeData updated = expected.withImprint(
                StampItem.getPattern(stamp),
                x
        );

        return commit(id, expected, updated);
    }

    public static boolean canApplySeal(
            EnvelopeState state,
            boolean hasImprint,
            boolean hasSeal,
            ItemStack seal
    ) {
        return state == EnvelopeState.CLOSED
                && hasImprint
                && !hasSeal
                && seal.getItem() instanceof SealItem
                && SealItem.hasData(seal)
                && SealBatch.isValidName(
                SealItem.getSealName(seal)
        );
    }

    public SealResult applySeal(
            UUID id,
            EnvelopeData expected,
            ItemStack sealStack,
            int x,
            int y
    ) {
        if (!isCurrent(id, expected)
                || !canApplySeal(
                expected.state(),
                expected.hasImprint(),
                expected.hasSeal(),
                sealStack
        )
                || !EnvelopeSealGeometry.canPlace(
                x,
                y,
                expected.imprintX()
        )) {
            return new SealResult(null, null);
        }

        UUID batchId = SealItem.getBatchId(sealStack);

        String name = SealItem.getSealName(sealStack);

        int number = SealItem.getSealNumber(sealStack);

        if (!sealStorage.isIssued(batchId, name, number)) {
            return new SealResult(
                    null,
                    "message.silentwars.seal_invalid"
            );
        }

        if (storage.isSealUsed(number)) {
            return new SealResult(
                    null,
                    "message.silentwars.seal_already_used"
            );
        }

        EnvelopeSeal seal = new EnvelopeSeal(
                batchId,
                name,
                number,
                x
        );

        EnvelopeData updated = commit(
                id,
                expected,
                expected.withSeal(seal)
        );

        if (updated == null) {
            return new SealResult(null, null);
        }

        sealStack.shrink(1);

        return new SealResult(updated, null);
    }

    public record SealResult(
            EnvelopeData data,
            String errorKey
    ) {
        public boolean success() {
            return data != null;
        }
    }
}