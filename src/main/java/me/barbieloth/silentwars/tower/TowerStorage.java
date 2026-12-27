package me.barbieloth.silentwars.tower;

import com.mojang.serialization.Codec;
import me.barbieloth.silentwars.SilentWars;

import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TowerStorage extends SavedData {

    private static final Codec<TowerStorage> CODEC =
            TowerData.CODEC.listOf()
                    .fieldOf("towers")
                    .xmap(
                            TowerStorage::new,
                            storage -> storage.getTowers()
                    )
                    .codec();

    private static final SavedDataType<TowerStorage> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "radio_towers"
                    ),
                    TowerStorage::new,
                    CODEC
            );

    private final Map<GlobalPos, TowerData> towers =
            new HashMap<>();

    private TowerStorage() {
    }

    private TowerStorage(List<TowerData> towers) {

        for (TowerData tower : towers) {

            this.towers.put(
                    tower.location(),
                    tower
            );
        }
    }

    public static TowerStorage get(MinecraftServer server) {

        return server.getDataStorage()
                .computeIfAbsent(TYPE);
    }

    public void put(TowerData tower) {

        TowerData previous = towers.put(
                tower.location(),
                tower
        );

        if (!tower.equals(previous)) {
            setDirty();
        }
    }

    public void remove(GlobalPos location) {

        if (towers.remove(location) != null) {
            setDirty();
        }
    }

    public TowerData find(GlobalPos location) {
        return towers.get(location);
    }

    public List<TowerData> getTowers() {
        return List.copyOf(towers.values());
    }
}