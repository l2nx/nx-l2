/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.partition.AccountAggregate;
import app.l2nx.highfive.partition.AccountState;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.account.model.AccountHardware;
import app.l2nx.highfive.repository.account.model.AccountPrimePoints;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/** Builds the aggregate that saves what a game account keeps. */
@Component
public class AccountStates {
    private static AccountStates instance;

    private final JdbcAggregateOperations template;
    private final AccountPrimePointsRepository primePoints;
    private final AccountHardwareRepository hardware;

    public AccountStates(
            JdbcAggregateOperations template,
            AccountPrimePointsRepository primePoints,
            AccountHardwareRepository hardware) {
        this.template = template;
        this.primePoints = primePoints;
        this.hardware = hardware;
        instance = this;
    }

    /** @param state as the load has read it: its rows are the first saved-rows */
    public AccountAggregate aggregate(UUID accountId, AccountState state) {
        return new AccountAggregate(
                accountId,
                List.of(
                        AggregatePart.keyed(
                                "account_prime_points",
                                state.primePointsRows(),
                                state::primePointsRows,
                                AccountPrimePoints::accountId,
                                new TemplatePartWriter<>(template),
                                () -> primePoints.findAllById(List.of(accountId))),
                        AggregatePart.keyed(
                                "account_hardware",
                                state.hardwareRows(),
                                state::hardwareRows,
                                AccountHardware::accountId,
                                new TemplatePartWriter<>(template),
                                () -> hardware.findAllById(List.of(accountId)))));
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static AccountStates getInstance() {
        final AccountStates current = instance;
        if (current == null) {
            throw new IllegalStateException("AccountStates is used before the Spring context created it.");
        }
        return current;
    }
}
