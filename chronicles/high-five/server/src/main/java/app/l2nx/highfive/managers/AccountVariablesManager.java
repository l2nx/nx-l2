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
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Component
public class AccountVariablesManager {
    private static volatile AccountVariablesManager instance;

    private final JdbcAggregateOperations template;
    private final AccountVariableRepository variableRepository;

    public AccountVariablesManager(JdbcAggregateOperations template, AccountVariableRepository variableRepository) {
        this.template = template;
        this.variableRepository = variableRepository;
        instance = this;
    }

    /**
     * @param snapshot the variables the load read, the first saved-rows; the secondary password's variables are left
     *     to their feature
     */
    public AccountAggregate aggregate(UUID accountId, Map<String, String> snapshot, AccountVariables variables) {
        final List<AccountVariable> loaded = snapshot.entrySet().stream()
                .map(variable -> AccountVariable.builder()
                        .id(new AccountVariable.Key(accountId, variable.getKey()))
                        .content(variable.getValue())
                        .build())
                .toList();
        return new AccountAggregate(
                accountId,
                List.of(new AggregatePart<>(
                        "account_variables",
                        index(loaded),
                        () -> index(variables.rows()),
                        new TemplatePartWriter<>(template),
                        held -> index(variableRepository.findAllWithoutPrefix(
                                accountId, SecondaryPasswordAuth.VARIABLE_PREFIX)))));
    }

    private static Map<AccountVariable.Key, AccountVariable> index(Collection<AccountVariable> rows) {
        final Map<AccountVariable.Key, AccountVariable> indexed = new HashMap<>();
        rows.forEach(row -> indexed.put(row.id(), row));
        return indexed;
    }

    public Map<String, String> findVariables(UUID accountId, String namePrefix) {
        final Map<String, String> variables = new HashMap<>();
        variableRepository
                .findByNamePrefix(accountId, namePrefix)
                .forEach(variable -> variables.put(variable.id().name(), variable.content()));
        return variables;
    }

    /**
     * Fails with a duplicate key error when the variable exists.
     */
    public void insertVariable(UUID accountId, String name, String content) {
        variableRepository.insert(accountId, name, content);
    }

    /**
     * @return whether the variable existed
     */
    public boolean updateVariable(UUID accountId, String name, String content) {
        return variableRepository.update(accountId, name, content);
    }

    public void saveVariable(UUID accountId, String name, String content) {
        variableRepository.upsert(accountId, name, content);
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
