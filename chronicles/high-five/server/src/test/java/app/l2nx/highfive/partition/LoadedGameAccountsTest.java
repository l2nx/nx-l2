/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AccountVariablesManager;
import app.l2nx.highfive.mechanics.variables.AccountVariables;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.repository.account.model.AccountVariable;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.List;
import java.util.Map;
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
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LoadedGameAccountsTest {
    private static final String POINTS = "PRIME_POINTS";

    private final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
    private final AccountVariableRepository variableRows = mock(AccountVariableRepository.class);
    private final LoadedGameAccounts registry = new LoadedGameAccounts();
    private final UUID accountId = EntityIds.next();
    private final Player trader = mock(Player.class);
    private final Player playing = mock(Player.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

    @BeforeEach
    void setUp() {
        new AccountVariablesManager(template, variableRows, mock(BackgroundQueries.class));
        when(template.insertAll(anyCollection())).thenAnswer(call -> call.getArgument(0));
        when(template.updateAll(anyCollection())).thenAnswer(call -> call.getArgument(0));
    }

    private AccountVariables attach(Player player, Map<String, String> snapshot) {
        return WorldLoopExtension.callInPass(() -> registry.attach(player, accountId, snapshot));
    }

    private void spend(AccountVariables variables, int points) {
        WorldLoopExtension.runInPass(() -> variables.set(POINTS, points));
    }

    private int points(AccountVariables variables) {
        return WorldLoopExtension.callInPass(() -> variables.getInt(POINTS, 0));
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

    // The writer hands over a view of the changed rows, not a list.
    private Collection<AccountVariable> points(int value) {
        final AccountVariable row = AccountVariable.builder()
                .id(new AccountVariable.Key(accountId, POINTS))
                .content(String.valueOf(value))
                .build();
        return argThat(rows -> List.copyOf(rows).equals(List.of(row)));
    }

    @Nested
    class Attach {
        @Test
        void attach_shouldShareOneInstance_betweenTheLoadedCharactersOfTheAccount() {
            final AccountVariables first = attach(trader, Map.of(POINTS, "100"));

            final AccountVariables actual = attach(playing, Map.of(POINTS, "100"));

            assertThat(actual).isSameAs(first);
        }

        @Test
        void attach_shouldDropTheSnapshot_whenTheAccountHasALiveInstance() {
            final AccountVariables live = attach(trader, Map.of(POINTS, "100"));
            spend(live, 40);

            final AccountVariables actual = attach(playing, Map.of(POINTS, "100"));

            assertThat(points(actual)).isEqualTo(40);
        }

        @Test
        void attach_shouldRegisterOneAccountAggregate_forTwoCharactersOfTheAccount() {
            attach(trader, Map.of(POINTS, "100"));
            final Aggregate first = registered().orElseThrow();

            attach(playing, Map.of(POINTS, "100"));

            assertThat(registered()).containsSame(first);
        }
    }

    @Nested
    class Detach {
        @Test
        void detach_shouldKeepTheAccountRegistered_whenAnotherCharacterHoldsIt() {
            final AccountVariables live = attach(trader, Map.of(POINTS, "100"));
            attach(playing, Map.of(POINTS, "100"));
            spend(live, 40);

            detach(trader);

            assertThat(held()).isTrue();
            assertThat(registered()).isPresent();
            assertThat(attach(trader, Map.of(POINTS, "100"))).isSameAs(live);
        }

        @Test
        void detach_shouldSaveTheVariablesAndForgetTheAccount_whenTheLastCharacterLeaves() {
            final AccountVariables live = attach(trader, Map.of(POINTS, "100"));
            spend(live, 40);

            detach(trader);

            verify(template).updateAll(points(40));
            assertThat(held()).isFalse();
            assertThat(registered()).isEmpty();
        }

        @Test
        void detach_shouldKeepTheInstanceInMemory_whenItsSaveFails() {
            final AccountVariables live = attach(trader, Map.of(POINTS, "100"));
            spend(live, 40);
            doThrow(new DataAccessResourceFailureException("database down"))
                    .when(template)
                    .updateAll(anyCollection());

            detach(trader);

            assertThat(held()).isTrue();
            assertThat(registered()).isPresent();
            final AccountVariables actual = attach(playing, Map.of(POINTS, "100"));
            assertThat(actual).isSameAs(live);
            assertThat(points(actual)).isEqualTo(40);
        }

        @Test
        void detach_shouldRetryTheSaveAndThenForgetTheAccount_whenTheSaveFailed() {
            final AccountVariables live = attach(trader, Map.of(POINTS, "100"));
            spend(live, 40);
            when(variableRows.findAllWithoutPrefix(accountId, SecondaryPasswordAuth.VARIABLE_PREFIX))
                    .thenReturn(List.of(AccountVariable.builder()
                            .id(new AccountVariable.Key(accountId, POINTS))
                            .content("100")
                            .build()));
            doThrow(new DataAccessResourceFailureException("database down"))
                    .doAnswer(call -> call.getArgument(0))
                    .when(template)
                    .updateAll(anyCollection());
            detach(trader);

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            verify(template, times(2)).updateAll(points(40));
            assertThat(held()).isFalse();
            assertThat(registered()).isEmpty();
        }

        @Test
        void detach_shouldSaveTheChangesOfACharacterThatCameAndLeft_whileTheReleaseSaveWasInFlight() {
            final Queue<Runnable> writes = new ArrayDeque<>();
            WorldLoopExtension.installWriteBehind(new AggregateWriter(
                    mock(JdbcTemplate.class), mock(PlatformTransactionManager.class), writes::add, meters));
            try {
                final AccountVariables live = attach(trader, Map.of(POINTS, "100"));
                spend(live, 40);
                WorldLoopExtension.runInPass(() -> registry.detach(trader, accountId));
                spend(attach(playing, Map.of(POINTS, "100")), 30);
                WorldLoopExtension.runInPass(() -> registry.detach(playing, accountId));

                runWrites(writes);
                runWrites(writes);

                verify(template).updateAll(points(30));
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
            attach(trader, Map.of());

            detach(playing);

            verify(template, never()).insertAll(anyCollection());
            assertThat(held()).isTrue();
        }
    }

    @Nested
    class Pin {
        @Test
        void pin_shouldKeepTheReleasedInstance_forALoadThatReadItsSnapshotBeforeTheRelease() {
            final AccountVariables live = attach(trader, Map.of(POINTS, "100"));
            WorldLoopExtension.runInPass(() -> registry.pin(accountId));
            spend(live, 40);
            WorldLoopExtension.runInPass(() -> registry.detach(trader, accountId));

            final AccountVariables actual = attach(playing, Map.of(POINTS, "100"));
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
            attach(trader, Map.of());

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> registry.unpin(accountId)))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
