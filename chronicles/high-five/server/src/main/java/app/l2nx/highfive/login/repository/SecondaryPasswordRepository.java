/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.repository;

import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The secondary passwords of the game accounts, written at once and by their feature alone: the save of an account does
 * not know them. There is no type for a row, so nothing prints a hash by accident.
 */
@Repository
@RequiredArgsConstructor
public class SecondaryPasswordRepository {
    private final JdbcClient jdbcClient;

    /** Fails with a duplicate key error when the account has a password. */
    public void insert(UUID accountId, String hash) {
        jdbcClient
                .sql("INSERT INTO account_secondary_passwords (account_id, password_hash) VALUES (?, ?)")
                .params(accountId, hash)
                .update();
    }

    public Optional<String> findHash(UUID accountId) {
        return jdbcClient
                .sql("SELECT password_hash FROM account_secondary_passwords WHERE account_id = ?")
                .param(accountId)
                .query(String.class)
                .optional();
    }

    public void replaceHash(UUID accountId, String hash) {
        jdbcClient
                .sql("UPDATE account_secondary_passwords SET password_hash = ? WHERE account_id = ?")
                .params(hash, accountId)
                .update();
    }

    /** @return the attempts with this one; atomic across concurrent sessions of the account */
    public int countAttempt(UUID accountId) {
        return jdbcClient.sql("""
                    UPDATE account_secondary_passwords SET wrong_attempts = wrong_attempts + 1
                    WHERE account_id = ?
                    RETURNING wrong_attempts\
                    """).param(accountId).query(Integer.class).single();
    }

    public void forgetAttempts(UUID accountId) {
        jdbcClient
                .sql("UPDATE account_secondary_passwords SET wrong_attempts = 0 WHERE account_id = ?")
                .param(accountId)
                .update();
    }
}
