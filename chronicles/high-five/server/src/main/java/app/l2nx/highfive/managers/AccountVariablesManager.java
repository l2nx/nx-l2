/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.mechanics.variables.AccountAggregate;
import app.l2nx.highfive.mechanics.variables.AccountVariables;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.repository.account.model.AccountVariable;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Component
public class AccountVariablesManager {
    private static AccountVariablesManager instance;

    private final JdbcAggregateOperations template;
    private final AccountVariableRepository variableRepository;

    public AccountVariablesManager(JdbcAggregateOperations template, AccountVariableRepository variableRepository) {
        this.template = template;
        this.variableRepository = variableRepository;
        instance = this;
    }

    /** @param snapshot the variables the load read, the first saved-rows */
    public AccountAggregate aggregate(UUID accountId, Map<String, String> snapshot, AccountVariables variables) {
        final List<AccountVariable> loaded = snapshot.entrySet().stream()
                .map(variable -> AccountVariable.builder()
                        .id(new AccountVariable.Key(accountId, variable.getKey()))
                        .content(variable.getValue())
                        .build())
                .toList();
        return new AccountAggregate(
                accountId,
                List.of(AggregatePart.keyed(
                        "account_variables",
                        loaded,
                        variables::rows,
                        AccountVariable::id,
                        new TemplatePartWriter<>(template),
                        () -> variableRepository.findAllByAccountId(accountId))));
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static AccountVariablesManager getInstance() {
        final AccountVariablesManager current = instance;
        if (current == null) {
            throw new IllegalStateException("AccountVariablesManager is used before the Spring context created it.");
        }
        return current;
    }
}
