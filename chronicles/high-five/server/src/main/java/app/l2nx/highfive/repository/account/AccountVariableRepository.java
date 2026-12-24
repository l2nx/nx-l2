/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.account;

import app.l2nx.highfive.repository.account.model.AccountVariable;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface AccountVariableRepository extends ListCrudRepository<AccountVariable, AccountVariable.Key> {
    @Query("SELECT * FROM account_variables WHERE account_id = :accountId")
    List<AccountVariable> findAllByAccountId(UUID accountId);
}
