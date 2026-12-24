/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AccountStates;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.account.model.AccountPrimePoints;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentMatchers;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LoadedGameAccountsTest {
    private static final StoredAccount HUNDRED = new StoredAccount(100, null);

    private final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
    private final DataAccessStrategy updates = mock(DataAccessStrategy.class);
    private final AccountPrimePointsRepository pointRows = mock(AccountPrimePointsRepository.class);
    private final LoadedGameAccounts registry = new LoadedGameAccounts();
    private final UUID accountId = EntityIds.next();
    private final Player trader = mock(Player.class);
    private final Player playing = mock(Player.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

    @BeforeEach
    void setUp() {
        new AccountStates(template, pointRows, mock(AccountHardwareRepository.class));
        when(template.insertAll(anyCollection())).thenAnswer(call -> call.getArgument(0));
        when(template.getDataAccessStrategy()).thenReturn(updates);
        when(updates.update(any(), any())).thenReturn(true);
    }

    private AccountState attach(Player player, StoredAccount snapshot) {
        return WorldLoopExtension.callInPass(() -> registry.attach(player, accountId, snapshot));
    }

    private void spend(AccountState account, int points) {
        WorldLoopExtension.runInPass(() -> account.setPrimePoints(points));
    }

    private long points(AccountState account) {
        return WorldLoopExtension.callInPass(account::getPrimePoints);
    }

    private boolean held() {
        return WorldLoopExtension.callInPass(() -> registry.isLoaded(accountId));
    }

    private Optional<Aggregate> registered() {
        return WorldLoopExtension.callInPass(() -> WorldPartition.writeBehind().find(accountId));
    }

    private void detach(Player player) {
        WorldLoopExtension.runInPass(() -> registry.detach(player, accountId));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private AccountPrimePoints row(long points) {
        return new AccountPrimePoints(accountId, points);
    }

    @Nested
    class Attach {
        @Test
        void attach_shouldShareOneInstance_betweenTheLoadedCharactersOfTheAccount() {
            final AccountState first = attach(trader, HUNDRED);

            final AccountState actual = attach(playing, HUNDRED);

            assertThat(actual).isSameAs(first);
        }

        @Test
        void attach_shouldDropTheSnapshot_whenTheAccountHasALiveInstance() {
            final AccountState live = attach(trader, HUNDRED);
            spend(live, 40);

            final AccountState actual = attach(playing, HUNDRED);

            assertThat(points(actual)).isEqualTo(40);
        }

        @Test
        void attach_shouldRegisterOneAccountAggregate_forTwoCharactersOfTheAccount() {
            attach(trader, HUNDRED);
            final Aggregate first = registered().orElseThrow();

            attach(playing, HUNDRED);

            assertThat(registered()).containsSame(first);
        }
    }

    @Nested
    class Detach {
        @Test
        void detach_shouldKeepTheAccountRegistered_whenAnotherCharacterHoldsIt() {
            final AccountState live = attach(trader, HUNDRED);
            attach(playing, HUNDRED);
            spend(live, 40);

            detach(trader);

            assertThat(held()).isTrue();
            assertThat(registered()).isPresent();
            assertThat(attach(trader, HUNDRED)).isSameAs(live);
        }

        @Test
        void detach_shouldSaveTheVariablesAndForgetTheAccount_whenTheLastCharacterLeaves() {
            final AccountState live = attach(trader, HUNDRED);
            spend(live, 40);

            detach(trader);

            verify(updates).update(row(40), AccountPrimePoints.class);
            assertThat(held()).isFalse();
            assertThat(registered()).isEmpty();
        }

        @Test
        void detach_shouldDeleteTheRow_whenTheLastPointsAreSpent() {
            final List<Object> deleted = new ArrayList<>();
            doAnswer(call -> {
                        call.<Iterable<?>>getArgument(0).forEach(deleted::add);
                        return null;
                    })
                    .when(template)
                    .deleteAll(ArgumentMatchers.<Iterable<?>>any());
            spend(attach(trader, HUNDRED), 0);

            detach(trader);

            assertThat(deleted).containsExactly(row(100));
            assertThat(held()).isFalse();
        }

        @Test
        void detach_shouldKeepTheInstanceInMemory_whenItsSaveFails() {
            final AccountState live = attach(trader, HUNDRED);
            spend(live, 40);
            doThrow(new DataAccessResourceFailureException("database down"))
                    .when(updates)
                    .update(any(), any());

            detach(trader);

            assertThat(held()).isTrue();
            assertThat(registered()).isPresent();
            final AccountState actual = attach(playing, HUNDRED);
            assertThat(actual).isSameAs(live);
            assertThat(points(actual)).isEqualTo(40);
        }

        @Test
        void detach_shouldRetryTheSaveAndThenForgetTheAccount_whenTheSaveFailed() {
            final AccountState live = attach(trader, HUNDRED);
            spend(live, 40);
            when(pointRows.findAllById(List.of(accountId))).thenReturn(List.of(row(100)));
            doThrow(new DataAccessResourceFailureException("database down"))
                    .doReturn(true)
                    .when(updates)
                    .update(any(), any());
            detach(trader);

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            verify(updates, times(2)).update(row(40), AccountPrimePoints.class);
            assertThat(held()).isFalse();
            assertThat(registered()).isEmpty();
        }

        @Test
        void detach_shouldSaveTheChangesOfACharacterThatCameAndLeft_whileTheReleaseSaveWasInFlight() {
            final Queue<Runnable> writes = new ArrayDeque<>();
            WorldLoopExtension.installWriteBehind(new AggregateWriter(
                    mock(JdbcTemplate.class), mock(PlatformTransactionManager.class), writes::add, meters));
            try {
                final AccountState live = attach(trader, HUNDRED);
                spend(live, 40);
                WorldLoopExtension.runInPass(() -> registry.detach(trader, accountId));
                spend(attach(playing, HUNDRED), 30);
                WorldLoopExtension.runInPass(() -> registry.detach(playing, accountId));

                runWrites(writes);
                runWrites(writes);

                verify(updates).update(row(30), AccountPrimePoints.class);
                assertThat(held()).isFalse();
                assertThat(registered()).isEmpty();
            } finally {
                WorldLoopExtension.installWriteBehind(new AggregateWriter(
                        mock(JdbcTemplate.class), mock(PlatformTransactionManager.class), Runnable::run, meters));
            }
        }

        private void runWrites(Queue<Runnable> writes) {
            while (!writes.isEmpty()) {
                writes.poll().run();
            }
            WorldLoopExtension.runInPass(() -> {});
        }

        @Test
        void detach_shouldSaveNothing_whenThePlayerHoldsNoInstance() {
            attach(trader, StoredAccount.NONE);

            detach(playing);

            verify(template, never()).insertAll(anyCollection());
            assertThat(held()).isTrue();
        }
    }

    @Nested
    class Pin {
        @Test
        void pin_shouldKeepTheReleasedInstance_forALoadThatReadItsSnapshotBeforeTheRelease() {
            final AccountState live = attach(trader, HUNDRED);
            WorldLoopExtension.runInPass(() -> registry.pin(accountId));
            spend(live, 40);
            WorldLoopExtension.runInPass(() -> registry.detach(trader, accountId));

            final AccountState actual = attach(playing, HUNDRED);
            WorldLoopExtension.runInPass(() -> registry.unpin(accountId));

            assertThat(actual).isSameAs(live);
            assertThat(points(actual)).isEqualTo(40);
            assertThat(held()).as("the built character holds it").isTrue();
        }

        @Test
        void unpin_shouldTakeTheAccountOutOfMemory_whenNoCharacterHoldsIt() {
            WorldLoopExtension.runInPass(() -> registry.pin(accountId));

            WorldLoopExtension.runInPass(() -> registry.unpin(accountId));

            assertThat(held()).isFalse();
        }

        @Test
        void unpin_shouldFail_whenTheAccountIsNotPinned() {
            attach(trader, StoredAccount.NONE);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> registry.unpin(accountId)))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
