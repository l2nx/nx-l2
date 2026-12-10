/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.account;

import app.l2nx.highfive.repository.account.model.AccountVariable;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

/**
 * The variables of an account. The ones under a name prefix of their own (the secondary password) are written by their
 * feature and stay out of the account's write-behind.
 */
public interface AccountVariableRepository extends ListCrudRepository<AccountVariable, AccountVariable.Key> {
    @Query("""
        SELECT * FROM account_variables
        WHERE account_id = :accountId AND NOT starts_with(name, :excludedPrefix)\
        """)
    List<AccountVariable> findAllWithoutPrefix(UUID accountId, String excludedPrefix);

    @Query("SELECT * FROM account_variables WHERE account_id = :accountId AND starts_with(name, :namePrefix)")
    List<AccountVariable> findByNamePrefix(UUID accountId, String namePrefix);

    /** Fails with a duplicate key error when the variable exists. */
    @Modifying
    @Query("INSERT INTO account_variables (account_id, name, content) VALUES (:accountId, :name, :content)")
    void insert(UUID accountId, String name, String content);

    /** @return whether the variable existed */
    @Modifying
    @Query("UPDATE account_variables SET content = :content WHERE account_id = :accountId AND name = :name")
    boolean update(UUID accountId, String name, String content);

    @Modifying
    @Query("""
        INSERT INTO account_variables (account_id, name, content)
        VALUES (:accountId, :name, :content)
        ON CONFLICT (account_id, name) DO UPDATE SET content = EXCLUDED.content\
        """)
    void upsert(UUID accountId, String name, String content);
}
