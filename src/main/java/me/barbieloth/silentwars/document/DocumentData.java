package me.barbieloth.silentwars.document;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;
import java.util.UUID;

public record DocumentData(
        String title,
        String text,
        Optional<Signature> signature
) {

    public static final int MAX_TITLE_LENGTH = 48;
    public static final int MAX_TEXT_LENGTH = 4096;

    public static final DocumentData EMPTY =
            new DocumentData(
                    "",
                    "",
                    Optional.empty()
            );

    public static final Codec<DocumentData> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.STRING
                                    .fieldOf("title")
                                    .forGetter(DocumentData::title),

                            Codec.STRING
                                    .fieldOf("text")
                                    .forGetter(DocumentData::text),

                            Signature.CODEC
                                    .optionalFieldOf("signature")
                                    .forGetter(DocumentData::signature)

                    ).apply(instance, DocumentData::new)
            );

    public static final StreamCodec<ByteBuf, DocumentData> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(MAX_TITLE_LENGTH),
                    DocumentData::title,

                    ByteBufCodecs.stringUtf8(MAX_TEXT_LENGTH),
                    DocumentData::text,

                    ByteBufCodecs.optional(Signature.STREAM_CODEC),
                    DocumentData::signature,

                    DocumentData::new
            );

    public DocumentData {

        if (!isValidTitle(title) || !isValidText(text)) {
            throw new IllegalArgumentException("Invalid document");
        }

        if (signature.isPresent()
                && (title.isBlank() || text.isBlank())) {

            throw new IllegalArgumentException("Empty signed document");
        }
    }

    public static boolean isValidTitle(String title) {

        return title != null
                && title.length() <= MAX_TITLE_LENGTH
                && title.codePoints().noneMatch(
                c -> Character.isISOControl(c) || c == '§'
        );
    }

    public static boolean isValidText(String text) {

        return text != null
                && text.length() <= MAX_TEXT_LENGTH
                && text.codePoints().noneMatch(
                c -> c == '§'
                        || (Character.isISOControl(c)
                        && c != '\n'
                        && c != '\t')
        );
    }

    public boolean isSigned() {
        return signature.isPresent();
    }

    public String getStamp() {

        return signature
                .map(Signature::stamp)
                .orElse(StampPattern.EMPTY);
    }

    public record Signature(
            UUID authorId,
            String authorName,
            String stamp
    ) {

        public static final Codec<Signature> CODEC =
                RecordCodecBuilder.create(instance ->
                        instance.group(
                                UUIDUtil.STRING_CODEC
                                        .fieldOf("author_id")
                                        .forGetter(Signature::authorId),

                                Codec.STRING
                                        .fieldOf("author_name")
                                        .forGetter(Signature::authorName),

                                Codec.STRING
                                        .fieldOf("stamp")
                                        .forGetter(Signature::stamp)

                        ).apply(instance, Signature::new)
                );

        public static final StreamCodec<ByteBuf, Signature> STREAM_CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC,
                        Signature::authorId,

                        ByteBufCodecs.stringUtf8(64),
                        Signature::authorName,

                        ByteBufCodecs.stringUtf8(
                                StampPattern.ENCODED_LENGTH
                        ),
                        Signature::stamp,

                        Signature::new
                );

        public Signature {

            if (authorId == null
                    || authorName == null
                    || authorName.isBlank()
                    || authorName.length() > 64
                    || !StampPattern.isValid(stamp)) {

                throw new IllegalArgumentException("Invalid signature");
            }
        }
    }
}