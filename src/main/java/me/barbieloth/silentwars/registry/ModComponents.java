package me.barbieloth.silentwars.registry;

import com.mojang.serialization.Codec;
import me.barbieloth.silentwars.SilentWars;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import me.barbieloth.silentwars.document.StampPattern;

public class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SilentWars.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FREQUENCY =
            COMPONENTS.registerComponentType("frequency",
                    b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ANTENNA =
            COMPONENTS.registerComponentType("antenna",
                    b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ANTENNA_TARGET =
            COMPONENTS.registerComponentType("antenna_target",
                    b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> TUNING =
            COMPONENTS.registerComponentType("tuning",
                    b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<UUID>> ENVELOPE_ID =
            COMPONENTS.registerComponentType(
                    "envelope_id",
                    b -> b.persistent(UUIDUtil.STRING_CODEC)
                            .networkSynchronized(UUIDUtil.STREAM_CODEC)
            );

    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<Integer>> ENVELOPE_STATE =
            COMPONENTS.registerComponentType(
                    "envelope_state",
                    b -> b.persistent(Codec.intRange(0, 3))
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
            );
    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<String>> STAMP_PATTERN =
            COMPONENTS.registerComponentType(
                    "stamp_pattern",
                    b -> b.persistent(Codec.STRING)
                            .networkSynchronized(
                                    ByteBufCodecs.stringUtf8(
                                            StampPattern.ENCODED_LENGTH
                                    )
                            )
            );
}