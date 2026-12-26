package me.barbieloth.silentwars.document;

import com.mojang.serialization.Codec;
import me.barbieloth.silentwars.SilentWars;

import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class EnvelopeStorage extends SavedData {

    private static final Codec<EnvelopeStorage> CODEC =
            Codec.unboundedMap(
                            UUIDUtil.STRING_CODEC,
                            EnvelopeData.CODEC
                    )
                    .fieldOf("envelopes")
                    .xmap(
                            EnvelopeStorage::new,
                            storage -> storage.envelopes
                    )
                    .codec();

    private static final SavedDataType<EnvelopeStorage> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "envelopes"
                    ),
                    EnvelopeStorage::new,
                    CODEC
            );

    private final Map<UUID, EnvelopeData> envelopes;

    private final Set<Integer> usedSealNumbers;

    private EnvelopeStorage() {
        this(Map.of());
    }

    private EnvelopeStorage(
            Map<UUID, EnvelopeData> envelopes
    ) {

        this.envelopes = new HashMap<>(envelopes);

        this.usedSealNumbers = new HashSet<>();

        for (EnvelopeData data : envelopes.values()) {

            data.seal().ifPresent(
                    seal -> usedSealNumbers.add(
                            seal.number()
                    )
            );
        }
    }

    public static EnvelopeStorage get(MinecraftServer server) {

        return server.getDataStorage()
                .computeIfAbsent(TYPE);
    }

    public UUID create() {

        UUID id;

        do {
            id = UUID.randomUUID();
        } while (envelopes.containsKey(id));

        envelopes.put(
                id,
                EnvelopeData.empty()
        );

        setDirty();

        return id;
    }

    public EnvelopeData find(UUID id) {
        return envelopes.get(id);
    }

    public boolean isSealUsed(int number) {
        return usedSealNumbers.contains(number);
    }

    public boolean replace(
            UUID id,
            EnvelopeData expected,
            EnvelopeData updated
    ) {

        if (expected == null || envelopes.get(id) != expected) {
            return false;
        }

        if (!expected.seal().equals(updated.seal())) {

            if (expected.hasSeal() || !updated.hasSeal()) {
                return false;
            }

            int number = updated.seal()
                    .orElseThrow()
                    .number();

            if (!usedSealNumbers.add(number)) {
                return false;
            }
        }

        envelopes.put(id, updated);

        setDirty();

        return true;
    }
}