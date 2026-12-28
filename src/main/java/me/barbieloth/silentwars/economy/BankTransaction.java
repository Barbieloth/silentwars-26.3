package me.barbieloth.silentwars.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record BankTransaction(
        int kind,
        long timestamp,
        int delta,
        int balance,
        int counterparty
) {

    public static final int DEPOSIT = 1;
    public static final int WITHDRAW = 2;
    public static final int TRANSFER_OUT = 3;
    public static final int TRANSFER_IN = 4;

    public static final Codec<BankTransaction> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.intRange(1, 4)
                                    .fieldOf("kind")
                                    .forGetter(BankTransaction::kind),

                            Codec.LONG
                                    .fieldOf("timestamp")
                                    .forGetter(BankTransaction::timestamp),

                            Codec.intRange(
                                            -BankAccount.MAX_BALANCE,
                                            BankAccount.MAX_BALANCE
                                    )
                                    .fieldOf("delta")
                                    .forGetter(BankTransaction::delta),

                            Codec.intRange(0, BankAccount.MAX_BALANCE)
                                    .fieldOf("balance")
                                    .forGetter(BankTransaction::balance),

                            Codec.intRange(-1, 9999)
                                    .fieldOf("counterparty")
                                    .forGetter(BankTransaction::counterparty)

                    ).apply(instance, BankTransaction::new)
            );
}