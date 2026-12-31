package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.industry.GridNode;
import me.barbieloth.silentwars.industry.Industry;
import me.barbieloth.silentwars.blockentity.TowerPlatformBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import me.barbieloth.silentwars.blockentity.MomoInactiveBlockEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {

    public static final DeferredRegister<BlockEntityType<?>>
            BLOCK_ENTITIES = DeferredRegister.create(
            Registries.BLOCK_ENTITY_TYPE,
            SilentWars.MODID
    );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GridNode>> GRID =
            BLOCK_ENTITIES.register("grid_node", () -> new BlockEntityType<>(GridNode::new, true, Industry.blocks()));

    public static final DeferredHolder<
            BlockEntityType<?>,
            BlockEntityType<TowerPlatformBlockEntity>>
            TOWER_PLATFORM =
            BLOCK_ENTITIES.register(
                    "tower_platform",
                    () -> new BlockEntityType<>(
                            TowerPlatformBlockEntity::new,
                            true,
                            ModBlocks.TOWER_PLATFORM_4.get(),
                            ModBlocks.TOWER_PLATFORM_8.get()
                    )
            );
    public static final DeferredHolder<
            BlockEntityType<?>,
            BlockEntityType<MomoInactiveBlockEntity>>
            MOMO_INACTIVE = BLOCK_ENTITIES.register(
            "momo_inactive",
            () -> new BlockEntityType<>(
                    MomoInactiveBlockEntity::new,
                    true,
                    ModBlocks.MOMO_INACTIVE.get()
            )
    );
}