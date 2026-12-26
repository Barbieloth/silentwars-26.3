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

    private EnvelopeStorage() {
        envelopes = new HashMap<>();
    }

    private EnvelopeStorage(Map<UUID, EnvelopeData> envelopes) {
        this.envelopes = new HashMap<>(envelopes);
    }

    public static EnvelopeStorage get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public UUID create() {
        UUID id;

        do {
            id = UUID.randomUUID();
        } while (envelopes.containsKey(id));

        envelopes.put(id, EnvelopeData.empty());

        setDirty();

        return id;
    }

    public EnvelopeData find(UUID id) {
        return envelopes.get(id);
    }

    public boolean replace(
            UUID id,
            EnvelopeData expected,
            EnvelopeData updated
    ) {
        if (expected == null || envelopes.get(id) != expected) {
            return false;
        }

        envelopes.put(id, updated);
        setDirty();

        return true;
    }
}