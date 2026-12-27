package me.barbieloth.silentwars.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record BankAccount(
        CardData card,
        String pinHash,
        int balance,
        int failedAttempts,
        long lockedUntil
) {

    public static final int MAX_BALANCE = 1_000_000_000;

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
                                    .forGetter(BankAccount::lockedUntil)

                    ).apply(instance, BankAccount::new)
            );

    public BankAccount withBalance(int value) {

        return new BankAccount(
                card,
                pinHash,
                value,
                failedAttempts,
                lockedUntil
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
                lockedUntil
        );
    }
}