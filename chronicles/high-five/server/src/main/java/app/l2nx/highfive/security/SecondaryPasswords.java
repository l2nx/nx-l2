/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.security;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.security.SecondaryPasswords.SecondaryPasswordCheck.Status;
import app.l2nx.password.PasswordAutoConfiguration;
import app.l2nx.password.PasswordHashRefusedException;
import app.l2nx.password.PasswordHashing;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Checks and stores secondary passwords on the {@link PasswordHashing} threads; answers arrive on the world loop. The
 * stored hash never leaves this class.
 */
@Slf4j
@Component
public final class SecondaryPasswords {
    /** Its variables are read and written in the database only: account variables never load them. */
    public static final String VARIABLE_PREFIX = "secauth_";

    private static final String HASH = VARIABLE_PREFIX + "pwd";
    private static final String ATTEMPTS = VARIABLE_PREFIX + "wte";
    private static final SecondaryPasswordCheck UNAVAILABLE = new SecondaryPasswordCheck(Status.UNAVAILABLE, 0);

    private static SecondaryPasswords instance;

    private final AccountVariableRepository variables;
    private final PasswordHashing hashing;
    private final PasswordEncoder encoder;
    private final LoginService login;
    private final BackgroundQueries queries;
    private final TransactionTemplate transactions;

    @Autowired
    public SecondaryPasswords(
            AccountVariableRepository variables,
            PasswordHashing hashing,
            LoginService login,
            BackgroundQueries queries,
            TransactionTemplate transactions) {
        this(variables, hashing, PasswordAutoConfiguration.argon2id(), login, queries, transactions);
    }

    public SecondaryPasswords(
            AccountVariableRepository variables,
            PasswordHashing hashing,
            PasswordEncoder encoder,
            LoginService login,
            BackgroundQueries queries,
            TransactionTemplate transactions) {
        this.variables = variables;
        this.hashing = hashing;
        this.encoder = encoder;
        this.login = login;
        this.queries = queries;
        this.transactions = transactions;
        instance = this;
    }

    /** Reads the database: only for the session lane that accepts a login, before the world loop drains the session. */
    public boolean exists(UUID accountId) {
        return variables.findContent(accountId, HASH).isPresent();
    }

    /** @param stored {@code false} when the account has a password already or nothing could be stored */
    public void create(UUID accountId, String password, Consumer<Boolean> stored) {
        submit(
                accountId,
                () -> {
                    variables.insert(accountId, HASH, encoder.encode(password));
                    return true;
                },
                false,
                stored);
    }

    public void check(UUID accountId, String password, int maxAttempts, Consumer<SecondaryPasswordCheck> onResult) {
        submit(accountId, () -> checkStored(accountId, password, maxAttempts), UNAVAILABLE, onResult);
    }

    /** Counts an attempt on {@code oldPassword} as {@link #check} does. */
    public void replace(
            UUID accountId,
            String oldPassword,
            String newPassword,
            int maxAttempts,
            Consumer<SecondaryPasswordCheck> onResult) {
        submit(
                accountId,
                () -> {
                    final SecondaryPasswordCheck check = checkStored(accountId, oldPassword, maxAttempts);
                    if (check.status() == Status.ACCEPTED) {
                        variables.upsert(accountId, HASH, encoder.encode(newPassword));
                    }
                    return check;
                },
                UNAVAILABLE,
                onResult);
    }

    /**
     * One transaction: apart, a crash between them would give the attempts back without a ban, or ban the owner again at
     * the first attempt after it.
     */
    public void ban(UUID accountId, Instant until, String ip) {
        final LoginCommand ban = login.bannedUntil(accountId, until, ip);
        queries.runUntilCommitted(
                "Ban of account " + accountId + " for its secondary password",
                () -> transactions.execute(status -> {
                    variables.upsert(accountId, ATTEMPTS, "0");
                    return login.storeCommand(ban);
                }),
                WorldPartition::offer,
                login::sendCommand);
    }

    private SecondaryPasswordCheck checkStored(UUID accountId, String password, int maxAttempts) {
        final String hash = variables.findContent(accountId, HASH).orElse(null);
        if (hash == null) {
            return UNAVAILABLE;
        }
        // Counted and committed before the check: a connection cut before the answer gives no free attempt.
        final int attempt = variables.increment(accountId, ATTEMPTS);
        if (attempt > maxAttempts) {
            return new SecondaryPasswordCheck(Status.EXHAUSTED, attempt);
        }
        if (matches(accountId, password, hash)) {
            variables.upsert(accountId, ATTEMPTS, "0");
            return new SecondaryPasswordCheck(Status.ACCEPTED, attempt - 1);
        }
        return new SecondaryPasswordCheck(attempt == maxAttempts ? Status.EXHAUSTED : Status.WRONG, attempt);
    }

    /** A stored hash the encoder cannot read, such as a bare SHA-1 one, counts as a wrong password. */
    private boolean matches(UUID accountId, String password, String hash) {
        try {
            return encoder.matches(password, hash);
        } catch (IllegalArgumentException e) {
            log.warn("The secondary password of account {} is stored in an encoding that is not accepted", accountId);
            return false;
        }
    }

    private <T> void submit(UUID accountId, Supplier<T> work, T unavailable, Consumer<T> onResult) {
        try {
            hashing.execute(() -> {
                final T result = runOrElse(accountId, work, unavailable);
                WorldPartition.offer(() -> onResult.accept(result));
            });
        } catch (PasswordHashRefusedException e) {
            log.warn("The secondary password of account {} was not processed: {}", accountId, e.getMessage());
            onResult.accept(unavailable);
        }
    }

    /** The session is held until the answer, so every failure must produce one. */
    private static <T> T runOrElse(UUID accountId, Supplier<T> work, T unavailable) {
        try {
            return work.get();
        } catch (RuntimeException | Error e) {
            log.warn("The secondary password of account {} was not processed", accountId, e);
            return unavailable;
        }
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static SecondaryPasswords getInstance() {
        final SecondaryPasswords current = instance;
        if (current == null) {
            throw new IllegalStateException("SecondaryPasswords is used before the Spring context created it.");
        }
        return current;
    }

    /** @param attempts the wrong ones in a row, this one included */
    @Builder(toBuilder = true)
    public record SecondaryPasswordCheck(Status status, int attempts) {
        public enum Status {
            ACCEPTED,
            WRONG,
            /** The last attempt allowed was wrong, or an earlier one was and its ban is not issued yet. */
            EXHAUSTED,
            /** The check did not finish; its attempt may already be counted. */
            UNAVAILABLE
        }
    }
}
