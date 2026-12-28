package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.entity.MomoEntity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {

    public static final DeferredRegister.Entities ENTITIES =
            DeferredRegister.createEntities(SilentWars.MODID);

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<MomoEntity>> MOMO =
            ENTITIES.registerEntityType(
                    "momo",
                    MomoEntity::new,
                    MobCategory.MISC,
                    builder -> builder
                            .sized(0.85F, 1.85F)
                            .clientTrackingRange(10)
                            .updateInterval(1)
            );

    public static void registerAttributes(
            EntityAttributeCreationEvent event
    ) {
        event.put(
                MOMO.get(),
                MomoEntity.createAttributes().build()
        );
    }

    private ModEntities() {
    }
}