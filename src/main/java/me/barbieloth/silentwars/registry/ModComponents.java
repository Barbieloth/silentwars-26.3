package me.barbieloth.silentwars.registry;

import com.mojang.serialization.Codec;
import me.barbieloth.silentwars.SilentWars;
import me.barbieloth.silentwars.momo.hardware.MomoGeneration;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.UUID;
import me.barbieloth.silentwars.industry.WireProfile;
import net.minecraft.core.UUIDUtil;
import me.barbieloth.silentwars.document.StampPattern;
import me.barbieloth.silentwars.document.EnvelopeImprintGeometry;
import me.barbieloth.silentwars.document.SealBatch;
import me.barbieloth.silentwars.document.EnvelopeSeal;
import me.barbieloth.silentwars.document.DocumentData;
import me.barbieloth.silentwars.tower.controller.ControllerConfiguration;
import net.minecraft.core.GlobalPos;
import me.barbieloth.silentwars.signal.FmBand;
import me.barbieloth.silentwars.economy.CardData;
import me.barbieloth.silentwars.economy.WalletData;
import me.barbieloth.silentwars.momo.MomoKeyData;
import me.barbieloth.silentwars.momo.MomoStoredData;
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
            DataComponentType<?>,
            DataComponentType<MomoStoredData>>
            MOMO_STORED_DATA = COMPONENTS.registerComponentType(
            "momo_stored_data",
            builder -> builder
                    .persistent(MomoStoredData.CODEC)
                    .networkSynchronized(
                            MomoStoredData.STREAM_CODEC
                    )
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
    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<DocumentData>> DOCUMENT_DATA =
            COMPONENTS.registerComponentType(
                    "document_data",
                    b -> b.persistent(DocumentData.CODEC)
                            .networkSynchronized(
                                    DocumentData.STREAM_CODEC
                            )
            );
    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<String>> ENVELOPE_IMPRINT =
            COMPONENTS.registerComponentType(
                    "envelope_imprint",
                    b -> b.persistent(Codec.STRING)
                            .networkSynchronized(
                                    ByteBufCodecs.stringUtf8(
                                            StampPattern.ENCODED_LENGTH
                                    )
                            )
            );

    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<Integer>> ENVELOPE_IMPRINT_X =
            COMPONENTS.registerComponentType(
                    "envelope_imprint_x",
                    b -> b.persistent(
                                    Codec.intRange(
                                            EnvelopeImprintGeometry.MIN_X,
                                            EnvelopeImprintGeometry.MAX_X
                                    )
                            )
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
            );
    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<UUID>> SEAL_BATCH_ID =
            COMPONENTS.registerComponentType(
                    "seal_batch_id",
                    b -> b.persistent(UUIDUtil.STRING_CODEC)
                            .networkSynchronized(UUIDUtil.STREAM_CODEC)
            );

    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<String>> SEAL_NAME =
            COMPONENTS.registerComponentType(
                    "seal_name",
                    b -> b.persistent(Codec.STRING)
                            .networkSynchronized(
                                    ByteBufCodecs.stringUtf8(
                                            SealBatch.MAX_NAME_LENGTH
                                    )
                            )
            );

    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<Integer>> SEAL_NUMBER =
            COMPONENTS.registerComponentType(
                    "seal_number",
                    b -> b.persistent(
                                    Codec.intRange(1, Integer.MAX_VALUE)
                            )
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
            );
    public static final DeferredHolder<
            DataComponentType<?>,
            DataComponentType<ControllerConfiguration>>
            CONTROLLER_CONFIGURATION =

            COMPONENTS.registerComponentType(
                    "controller_configuration",
                    b -> b.persistent(
                                    ControllerConfiguration.CODEC
                            )
                            .networkSynchronized(
                                    ControllerConfiguration.STREAM_CODEC
                            )
            );
    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<Integer>> SEAL_REMAINING =
            COMPONENTS.registerComponentType(
                    "seal_remaining",
                    b -> b.persistent(
                                    Codec.intRange(0, SealBatch.CAPACITY)
                            )
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
            );
    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<EnvelopeSeal>> ENVELOPE_SEAL =
            COMPONENTS.registerComponentType(
                    "envelope_seal",
                    b -> b.persistent(EnvelopeSeal.CODEC)
                            .networkSynchronized(
                                    EnvelopeSeal.STREAM_CODEC
                            )
            );
    public static final DeferredHolder<
            DataComponentType<?>,
            DataComponentType<Integer>> FM_CHANNEL =

            COMPONENTS.registerComponentType(
                    "fm_channel",
                    b -> b.persistent(
                                    Codec.intRange(
                                            FmBand.MIN_CHANNEL,
                                            FmBand.MAX_CHANNEL
                                    )
                            )
                            .networkSynchronized(
                                    ByteBufCodecs.VAR_INT
                            )
            );

    public static final DeferredHolder<
            DataComponentType<?>,
            DataComponentType<Boolean>> FM_ENABLED =

            COMPONENTS.registerComponentType(
                    "fm_enabled",
                    b -> b.persistent(Codec.BOOL)
                            .networkSynchronized(
                                    ByteBufCodecs.BOOL
                            )
            );

    public static final DeferredHolder<
            DataComponentType<?>,
            DataComponentType<GlobalPos>> BROADCAST_TOWER =

            COMPONENTS.registerComponentType(
                    "broadcast_tower",
                    b -> b.persistent(GlobalPos.CODEC)
                            .networkSynchronized(
                                    GlobalPos.STREAM_CODEC
                            )
            );

    public static final DeferredHolder<
            DataComponentType<?>,
            DataComponentType<Integer>> BROADCAST_PORT =

            COMPONENTS.registerComponentType(
                    "broadcast_port",
                    b -> b.persistent(
                                    Codec.intRange(0, 7)
                            )
                            .networkSynchronized(
                                    ByteBufCodecs.VAR_INT
                            )
            );
    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<WalletData>>
            WALLET_DATA = COMPONENTS.registerComponentType(
            "wallet_data",
            builder -> builder
                    .persistent(WalletData.CODEC)
                    .networkSynchronized(
                            WalletData.STREAM_CODEC
                    )
    );

    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<UUID>>
            BANK_CARD_ID = COMPONENTS.registerComponentType(
            "bank_card_id",
            builder -> builder
                    .persistent(UUIDUtil.STRING_CODEC)
                    .networkSynchronized(
                            UUIDUtil.STREAM_CODEC
                    )
    );

    public static final DeferredHolder<
            DataComponentType<?>, DataComponentType<CardData>>
            BANK_CARD_DATA = COMPONENTS.registerComponentType(
            "bank_card_data",
            builder -> builder
                    .persistent(CardData.CODEC)
                    .networkSynchronized(
                            CardData.STREAM_CODEC
                    )
    );
    public static final DeferredHolder<
            DataComponentType<?>,
            DataComponentType<MomoKeyData>>
            MOMO_KEY_DATA = COMPONENTS.registerComponentType(
            "momo_key_data",
            builder -> builder
                    .persistent(MomoKeyData.CODEC)
                    .networkSynchronized(
                            MomoKeyData.STREAM_CODEC
                    )
    );
    public static final DeferredHolder<
            DataComponentType<?>,
            DataComponentType<Integer>>
            MOMO_PART_WEAR = COMPONENTS.registerComponentType(
            "momo_part_wear",
            builder -> builder
                    .persistent(Codec.intRange(0, 10000))
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>>
            BOARD_LAYOUT = COMPONENTS.registerComponentType("board_layout",
                    builder -> builder.persistent(Codec.string(63,63)).networkSynchronized(ByteBufCodecs.stringUtf8(63)));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>>
            WIRE_START = COMPONENTS.registerComponentType("wire_start",
                    builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WireProfile>>
            WIRE_PROFILE = COMPONENTS.registerComponentType("wire_profile",
                    builder -> builder.persistent(WireProfile.CODEC).networkSynchronized(WireProfile.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>>
            WIRE_PORT = COMPONENTS.registerComponentType("wire_port",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>>
            WIRE_CUT = COMPONENTS.registerComponentType("wire_cut",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>>
            WIRE_ROUTE = COMPONENTS.registerComponentType("wire_route",
                    builder -> builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.LONG));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>>
            MOMO_TARGET = COMPONENTS.registerComponentType(
            "momo_target",
            builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MomoGeneration>>
            MOMO_GENERATION = COMPONENTS.registerComponentType(
            "momo_generation",
            builder -> builder
                    .persistent(MomoGeneration.CODEC)
                    .networkSynchronized(MomoGeneration.STREAM_CODEC)
    );
}
