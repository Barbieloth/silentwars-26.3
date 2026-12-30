package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.blocks.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(SilentWars.MODID);

    public static final DeferredBlock<RadioTowerBlock> RADIO_MAST =
            BLOCKS.registerBlock(
                    "radio_mast",
                    properties -> new RadioTowerBlock(
                            properties,
                            false
                    ),
                    () -> BlockBehaviour.Properties.of()
                            .strength(4.0F, 6.0F)
                            .sound(SoundType.METAL)
                            .noOcclusion()
                            .pushReaction(PushReaction.IMMOVEABLE)
            );
    public static final DeferredBlock<MomoInactiveBlock> MOMO_INACTIVE =
            BLOCKS.registerBlock(
                    "momo_inactive",
                    MomoInactiveBlock::new,
                    () -> BlockBehaviour.Properties.of()
                            .strength(2.0F, 4.0F)
                            .sound(SoundType.METAL)
                            .noOcclusion()
                            .pushReaction(PushReaction.IMMOVEABLE)
            );
    public static final DeferredBlock<RadioTowerBlock> RADIO_ANTENNA =
            BLOCKS.registerBlock(
                    "radio_antenna",
                    properties -> new RadioTowerBlock(
                            properties,
                            true
                    ),
                    () -> BlockBehaviour.Properties.of()
                            .strength(3.0F, 5.0F)
                            .sound(SoundType.METAL)
                            .noOcclusion()
                            .pushReaction(PushReaction.IMMOVEABLE)
            );

    public static final DeferredBlock<TowerPlatformBlock>
            TOWER_PLATFORM_4 =
            platform("tower_platform_4", 4);

    public static final DeferredBlock<TowerPlatformBlock>
            TOWER_PLATFORM_8 =
            platform("tower_platform_8", 8);

    private static DeferredBlock<TowerPlatformBlock> platform(
            String name,
            int slots
    ) {
        return BLOCKS.registerBlock(
                name,
                properties -> new TowerPlatformBlock(
                        properties,
                        slots
                ),
                () -> BlockBehaviour.Properties.of()
                        .strength(4.0F, 6.0F)
                        .sound(SoundType.METAL)
                        .noOcclusion()
                        .pushReaction(PushReaction.IMMOVEABLE)
        );

    }
    public static final DeferredBlock<AtmBlock> ATM =
            BLOCKS.registerBlock(
                    "atm",
                    AtmBlock::new,
                    () -> BlockBehaviour.Properties.of()
                            .strength(5.0F, 6.0F)
                            .sound(SoundType.METAL)
                            .noOcclusion()
                            .pushReaction(PushReaction.IMMOVEABLE)
            );
    public static final DeferredBlock<MomoChargerBlock> MOMO_CHARGER = BLOCKS.registerBlock(
            "momo_charger", MomoChargerBlock::new,
            () -> BlockBehaviour.Properties.of().strength(4.0F, 6.0F).sound(SoundType.METAL)
                    .lightLevel(state -> 6).pushReaction(PushReaction.IMMOVEABLE));

    public static final DeferredBlock<Block> MOMO_COMPUTE_NODE = BLOCKS.registerBlock(
            "momo_compute_node", Block::new,
            () -> BlockBehaviour.Properties.of().strength(4.0F, 6.0F).sound(SoundType.METAL));

    public static final DeferredBlock<MomoServiceBedBlock>
            MOMO_SERVICE_BED = BLOCKS.registerBlock(
            "momo_service_bed",
            properties ->
                    new MomoServiceBedBlock(properties, false),

            () -> BlockBehaviour.Properties.of()
                    .strength(4.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.IMMOVEABLE)
    );

    public static final DeferredBlock<MomoServiceBedBlock>
            MOMO_SERVICE_BED_END = BLOCKS.registerBlock(
            "momo_service_bed_end",
            properties ->
                    new MomoServiceBedBlock(properties, true),

            () -> BlockBehaviour.Properties.of()
                    .strength(4.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.IMMOVEABLE)
    );
}