package me.barbieloth.silentwars.registry;

import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.blocks.RadioTowerBlock;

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
                            .pushReaction(PushReaction.PUSH)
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
                            .pushReaction(PushReaction.PUSH)
            );
}