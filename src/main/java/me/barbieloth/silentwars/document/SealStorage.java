package me.barbieloth.silentwars.document;

import com.mojang.serialization.Codec;
import me.barbieloth.silentwars.SilentWars;

import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SealStorage extends SavedData {

    private static final Codec<SealStorage> CODEC =
            Codec.unboundedMap(
                            UUIDUtil.STRING_CODEC,
                            SealBatch.CODEC
                    )
                    .fieldOf("batches")
                    .xmap(
                            SealStorage::new,
                            storage -> storage.batches
                    )
                    .codec();

    private static final SavedDataType<SealStorage> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "seal_batches"
                    ),
                    SealStorage::new,
                    CODEC
            );

    private final Map<UUID, SealBatch> batches;

    private SealStorage() {
        batches = new HashMap<>();
    }

    private SealStorage(Map<UUID, SealBatch> batches) {
        this.batches = new HashMap<>(batches);
    }

    public static SealStorage get(MinecraftServer server) {

        return server.getDataStorage()
                .computeIfAbsent(TYPE);
    }

    public UUID create(String name) {

        if (!SealBatch.isValidName(name)) {
            return null;
        }

        long firstNumber = 1;

        for (SealBatch batch : batches.values()) {

            firstNumber = Math.max(
                    firstNumber,
                    (long) batch.firstNumber() + SealBatch.CAPACITY
            );
        }

        if (firstNumber > Integer.MAX_VALUE - SealBatch.CAPACITY + 1) {
            return null;
        }

        UUID id;

        do {
            id = UUID.randomUUID();
        } while (batches.containsKey(id));

        batches.put(
                id,
                new SealBatch(
                        name,
                        (int) firstNumber,
                        0
                )
        );

        setDirty();

        return id;
    }

    public SealBatch find(UUID id) {
        return batches.get(id);
    }

    public int issue(UUID id) {

        SealBatch batch = batches.get(id);

        if (batch == null || batch.isEmpty()) {
            return -1;
        }

        int number = batch.nextNumber();

        batches.put(id, batch.issue());

        setDirty();

        return number;
    }

    public boolean isIssued(
            UUID id,
            String name,
            int number
    ) {

        SealBatch batch = batches.get(id);

        return batch != null
                && batch.name().equals(name)
                && number >= batch.firstNumber()
                && (long) number < (long) batch.firstNumber() + batch.issued();
    }
}