/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.mechanics.variables.AccountAggregate;
import app.l2nx.highfive.mechanics.variables.AccountVariables;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.repository.account.model.AccountVariable;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AccountVariablesManager {
    private static AccountVariablesManager instance;

    private final JdbcAggregateOperations template;
    private final AccountVariableRepository variableRepository;
    private final BackgroundQueries queries;

    public AccountVariablesManager(
            JdbcAggregateOperations template, AccountVariableRepository variableRepository, BackgroundQueries queries) {
        this.template = template;
        this.variableRepository = variableRepository;
        this.queries = queries;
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
                List.of(AggregatePart.keyed(
                        "account_variables",
                        loaded,
                        variables::rows,
                        AccountVariable::id,
                        new TemplatePartWriter<>(template),
                        () -> variableRepository.findAllWithoutPrefix(
                                accountId, SecondaryPasswordAuth.VARIABLE_PREFIX))));
    }

    /**
     * Reads by database: the secondary password reads its variables while the login is accepted, before the session
     * is drained by the world loop.
     */
    public Map<String, String> findVariables(UUID accountId, String namePrefix) {
        final Map<String, String> variables = new HashMap<>();
        variableRepository
                .findByNamePrefix(accountId, namePrefix)
                .forEach(variable -> variables.put(variable.id().name(), variable.content()));
        return variables;
    }

    /**
     * @param inserted on the world loop: {@code false} when the variable exists or the write failed
     */
    public void insertVariable(UUID accountId, String name, String content, Consumer<Boolean> inserted) {
        queries.run(
                () -> {
                    variableRepository.insert(accountId, name, content);
                    return true;
                },
                WorldPartition::offer,
                inserted,
                failure -> {
                    log.error("Variable {} of account {} not inserted", name, accountId, failure);
                    inserted.accept(false);
                });
    }

    /**
     * @param updated on the world loop: {@code false} when the variable is missing or the write failed
     */
    public void updateVariable(UUID accountId, String name, String content, Consumer<Boolean> updated) {
        queries.run(
                () -> variableRepository.update(accountId, name, content), WorldPartition::offer, updated, failure -> {
                    log.error("Variable {} of account {} not updated", name, accountId, failure);
                    updated.accept(false);
                });
    }

    /**
     * @param saved runs on the world loop once the write ended, whether it was stored or failed and logged
     */
    public void saveVariable(UUID accountId, String name, String content, Runnable saved) {
        queries.run(
                () -> {
                    variableRepository.upsert(accountId, name, content);
                    return true;
                },
                WorldPartition::offer,
                stored -> saved.run(),
                failure -> {
                    log.error("Variable {} of account {} not saved", name, accountId, failure);
                    saved.run();
                });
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
