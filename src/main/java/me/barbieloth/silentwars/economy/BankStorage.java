package me.barbieloth.silentwars.economy;

import com.mojang.serialization.Codec;

import me.barbieloth.silentwars.SilentWars;

import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.List;

public final class BankStorage extends SavedData {

    private static final SecureRandom RANDOM =
            new SecureRandom();

    private static final Codec<BankStorage> CODEC =
            Codec.unboundedMap(
                            UUIDUtil.STRING_CODEC,
                            BankAccount.CODEC
                    )
                    .fieldOf("accounts")
                    .xmap(
                            BankStorage::new,
                            storage -> storage.accounts
                    )
                    .codec();

    private static final SavedDataType<BankStorage> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath(
                            SilentWars.MODID,
                            "bank_accounts"
                    ),
                    BankStorage::new,
                    CODEC
            );

    private final Map<UUID, BankAccount> accounts;

    private BankStorage() {

        this(Map.of());
    }

    private BankStorage(
            Map<UUID, BankAccount> accounts
    ) {

        this.accounts = new HashMap<>(accounts);
    }

    public static BankStorage get(
            MinecraftServer server
    ) {

        return server.getDataStorage()
                .computeIfAbsent(TYPE);
    }

    public IssuedCard issue(String owner) {

        UUID id;

        do {

            id = UUID.randomUUID();

        } while (accounts.containsKey(id));

        String number;

        do {

            number = String.format(
                    Locale.ROOT,
                    "0000%012d",
                    RANDOM.nextLong(1_000_000_000_000L)
            );

        } while (numberExists(number));

        String cvv = String.format(
                Locale.ROOT,
                "%03d",
                RANDOM.nextInt(1000)
        );

        String pin = String.format(
                Locale.ROOT,
                "%04d",
                RANDOM.nextInt(10000)
        );

        CardData card = new CardData(
                number,
                owner,
                CardData.currentMonth() + 60,
                cvv
        );

        accounts.put(
                id,
                new BankAccount(
                        card,
                        hash(id, pin),
                        0,
                        0,
                        0L
                )
        );

        setDirty();

        return new IssuedCard(id, card, pin);
    }

    private boolean numberExists(String number) {

        return accounts.values()
                .stream()
                .anyMatch(account ->
                        account.card().number().equals(number)
                );
    }

    public boolean valid(
            UUID id,
            CardData card
    ) {

        BankAccount account = accounts.get(id);

        return account != null
                && account.card().equals(card)
                && !account.card().expired();
    }

    public boolean locked(UUID id) {

        BankAccount account = accounts.get(id);

        return account == null
                || account.lockedUntil()
                > System.currentTimeMillis();
    }

    public boolean authenticate(
            UUID id,
            String pin
    ) {

        BankAccount account = accounts.get(id);

        if (account == null
                || account.card().expired()
                || locked(id)
                || !pin.matches("[0-9]{4}")) {

            return false;
        }

        if (account.pinHash().equals(hash(id, pin))) {

            accounts.put(
                    id,
                    account.withSecurity(0, 0L)
            );

            setDirty();

            return true;
        }

        int attempts = account.failedAttempts() + 1;

        long lockedUntil = 0L;

        if (attempts >= 3) {

            attempts = 0;

            lockedUntil =
                    System.currentTimeMillis() + 60_000L;
        }

        accounts.put(
                id,
                account.withSecurity(
                        attempts,
                        lockedUntil
                )
        );

        setDirty();

        return false;
    }

    public int balance(UUID id) {

        BankAccount account = accounts.get(id);

        return account == null
                ? 0
                : account.balance();
    }

    public boolean changeBalance(
            UUID id,
            long delta
    ) {

        BankAccount account = accounts.get(id);

        if (account == null) {
            return false;
        }

        long updated = account.balance() + delta;

        if (updated < 0
                || updated > BankAccount.MAX_BALANCE) {

            return false;
        }

        accounts.put(
                id,
                account.withBalance((int) updated)
        );

        setDirty();

        return true;
    }

    private static String hash(
            UUID id,
            String pin
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] result = digest.digest(
                    (id + ":" + pin)
                            .getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(result);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(exception);
        }
    }

    public record IssuedCard(
            UUID id,
            CardData card,
            String pin
    ){}
    public enum TransferResult {
        SUCCESS,
        INVALID_AMOUNT,
        SENDER_INVALID,
        RECIPIENT_INVALID,
        SELF_TRANSFER,
        INSUFFICIENT_FUNDS,
        LIMIT_EXCEEDED
    }

    public TransferResult transfer(
            UUID senderId,
            String recipientNumber,
            int amount
    ) {
        if (amount <= 0 || amount > BankAccount.MAX_BALANCE) {
            return TransferResult.INVALID_AMOUNT;
        }

        BankAccount sender = accounts.get(senderId);

        if (sender == null
                || sender.card().expired()
                || locked(senderId)) {
            return TransferResult.SENDER_INVALID;
        }

        if (recipientNumber == null
                || !recipientNumber.matches("[0-9]{16}")) {
            return TransferResult.RECIPIENT_INVALID;
        }

        if (sender.card().number().equals(recipientNumber)) {
            return TransferResult.SELF_TRANSFER;
        }

        UUID recipientId = null;
        BankAccount recipient = null;

        for (var entry : accounts.entrySet()) {
            if (entry.getValue().card().number().equals(recipientNumber)) {
                recipientId = entry.getKey();
                recipient = entry.getValue();
                break;
            }
        }

        if (recipient == null || recipient.card().expired()) {
            return TransferResult.RECIPIENT_INVALID;
        }

        if (sender.balance() < amount) {
            return TransferResult.INSUFFICIENT_FUNDS;
        }

        long updated = (long) recipient.balance() + amount;

        if (updated > BankAccount.MAX_BALANCE) {
            return TransferResult.LIMIT_EXCEEDED;
        }

        long timestamp = System.currentTimeMillis();

        accounts.put(
                senderId,
                sender.withBalance(sender.balance() - amount)
                        .withTransaction(
                                BankTransaction.TRANSFER_OUT,
                                timestamp,
                                -amount,
                                lastFour(recipient.card().number())
                        )
        );

        accounts.put(
                recipientId,
                recipient.withBalance((int) updated)
                        .withTransaction(
                                BankTransaction.TRANSFER_IN,
                                timestamp,
                                amount,
                                lastFour(sender.card().number())
                        )
        );

        setDirty();

        return TransferResult.SUCCESS;
    }
    public List<BankTransaction> history(UUID id) {
        BankAccount account = accounts.get(id);

        return account == null
                ? List.of()
                : account.history();
    }

    public void recordCash(UUID id, int delta) {
        BankAccount account = accounts.get(id);

        if (account == null || delta == 0) {
            return;
        }

        int kind = delta > 0
                ? BankTransaction.DEPOSIT
                : BankTransaction.WITHDRAW;

        accounts.put(
                id,
                account.withTransaction(
                        kind,
                        System.currentTimeMillis(),
                        delta,
                        -1
                )
        );

        setDirty();
    }

    private static int lastFour(String number) {
        if (number == null || !number.matches("[0-9]{16}")) {
            return -1;
        }

        return Integer.parseInt(number.substring(12));
    }
}