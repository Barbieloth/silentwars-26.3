package me.barbieloth.silentwars.signal;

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

public class Callsigns extends SavedData {
    private static final Codec<Callsigns> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING)
            .fieldOf("callsigns")
            .xmap(Callsigns::new, data -> data.names)
            .codec();

    private static final SavedDataType<Callsigns> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(SilentWars.MODID, "callsigns"), Callsigns::new, CODEC);

    private final Map<UUID, String> names;

    private Callsigns() {
        this.names = new HashMap<>();
    }

    private Callsigns(Map<UUID, String> names) {
        this.names = new HashMap<>(names);
    }

    public static Callsigns get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public String of(UUID player) {
        return names.get(player);
    }

    public boolean set(UUID player, String name) {
        boolean taken = names.entrySet().stream()
                .anyMatch(e -> !e.getKey().equals(player) && e.getValue().equalsIgnoreCase(name));
        if (taken) return false;
        names.put(player, name);
        setDirty();
        return true;
    }

    public void remove(UUID player) {
        if (names.remove(player) != null) setDirty();
    }
}