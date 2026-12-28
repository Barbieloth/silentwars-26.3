package me.barbieloth.silentwars.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

public record BankAccount(
        CardData card,
        String pinHash,
        int balance,
        int failedAttempts,
        long lockedUntil,
        List<BankTransaction> history
) {

    public static final int MAX_BALANCE = 1_000_000_000;
    public static final int HISTORY_LIMIT = 100;

    public static final Codec<BankAccount> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(

                            CardData.CODEC.fieldOf("card")
                                    .forGetter(BankAccount::card),

                            Codec.STRING.fieldOf("pin_hash")
                                    .forGetter(BankAccount::pinHash),

                            Codec.intRange(0, MAX_BALANCE)
                                    .fieldOf("balance")
                                    .forGetter(BankAccount::balance),

                            Codec.intRange(0, 2)
                                    .fieldOf("failed_attempts")
                                    .forGetter(BankAccount::failedAttempts),

                            Codec.LONG.fieldOf("locked_until")
                                    .forGetter(BankAccount::lockedUntil),

                            BankTransaction.CODEC.listOf()
                                    .optionalFieldOf("history", List.of())
                                    .forGetter(BankAccount::history)

                    ).apply(instance, BankAccount::new)
            );

    public BankAccount {
        history = List.copyOf(
                history.subList(
                        0,
                        Math.min(history.size(), HISTORY_LIMIT)
                )
        );
    }

    public BankAccount(
            CardData card,
            String pinHash,
            int balance,
            int failedAttempts,
            long lockedUntil
    ) {
        this(
                card,
                pinHash,
                balance,
                failedAttempts,
                lockedUntil,
                List.of()
        );
    }

    public BankAccount withBalance(int value) {
        return new BankAccount(
                card,
                pinHash,
                value,
                failedAttempts,
                lockedUntil,
                history
        );
    }

    public BankAccount withSecurity(
            int attempts,
            long lockedUntil
    ) {
        return new BankAccount(
                card,
                pinHash,
                balance,
                attempts,
                lockedUntil,
                history
        );
    }

    public BankAccount withTransaction(
            int kind,
            long timestamp,
            int delta,
            int counterparty
    ) {
        List<BankTransaction> updated = new ArrayList<>();

        updated.add(
                new BankTransaction(
                        kind,
                        timestamp,
                        delta,
                        balance,
                        counterparty
                )
        );

        updated.addAll(
                history.subList(
                        0,
                        Math.min(
                                history.size(),
                                HISTORY_LIMIT - 1
                        )
                )
        );

        return new BankAccount(
                card,
                pinHash,
                balance,
                failedAttempts,
                lockedUntil,
                updated
        );
    }
}