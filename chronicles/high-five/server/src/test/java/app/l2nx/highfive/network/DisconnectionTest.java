/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("io.micrometer.core.instrument.Metrics.globalRegistry")
class DisconnectionTest {
    // A failed save leaves its retries armed on the loop, where they would count into the next test.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int HANDLE = 0x10000001;
    private static final Duration FIRST_PAUSE = Duration.ofSeconds(1);

    private final Player player = mock(Player.class);
    private final IdManager ids = mock(IdManager.class);
    private final UUID characterId = EntityIds.next();
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<Integer> written = new ArrayList<>();
    private final List<Integer> deleted = new ArrayList<>();
    private int writeFailures;
    private int writeAttempts;
    private MockedStatic<IdManager> idManager;

    private final class RowWriter implements PartWriter<Integer> {
        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            writeAttempts++;
            if (writeFailures > 0) {
                writeFailures--;
                throw new IllegalStateException("database down");
            }
            written.addAll(rows);
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {
            deleted.addAll(rows);
        }
    }

    @BeforeEach
    void bindIds() {
        when(player.getObjectId()).thenReturn(HANDLE);
        when(ids.findId(HANDLE)).thenReturn(Optional.of(characterId));
        idManager = mockStatic(IdManager.class);
        idManager.when(IdManager::getInstance).thenReturn(ids);
        Metrics.addRegistry(meters);
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .register(CharacterAggregate.builder()
                        .id(characterId)
                        .player(player)
                        .parts(List.of())
                        .build()));
    }

    private void registerChanged() {
        registerChanged(characterId, player, 2);
    }

    private void registerChanged(UUID id, Player owner, int level) {
        registerChanged(id, owner, () -> level);
    }

    private void registerChanged(UUID id, Player owner, IntSupplier level) {
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .register(CharacterAggregate.builder()
                        .id(id)
                        .player(owner)
                        .parts(List.of(new AggregatePart<>(
                                "test_rows",
                                Map.of("level", 1),
                                () -> Map.of("level", level.getAsInt()),
                                new RowWriter(),
                                held -> Map.of("level", 1))))
                        .build()));
    }

    private Queue<Runnable> queuedWrites() {
        final Queue<Runnable> writes = new ArrayDeque<>();
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                mock(JdbcTemplate.class), mock(PlatformTransactionManager.class), writes::add, meters));
        return writes;
    }

    private static void runWrites(Queue<Runnable> writes) {
        while (!writes.isEmpty()) {
            writes.poll().run();
        }
        WorldLoopExtension.runInPass(() -> {});
    }

    private boolean registered() {
        return WorldLoopExtension.callInPass(
                () -> WorldPartition.writeBehind().find(characterId).isPresent());
    }

    @AfterEach
    void releaseIds() {
        idManager.close();
        Metrics.removeRegistry(meters);
    }

    private boolean loaded() {
        return WorldLoopExtension.callInPass(
                () -> WorldPartition.loadedCharacters().find(characterId).isPresent());
    }

    private double saveFailures() {
        return meters.get("l2nx.character.logout.save.failures").counter().count();
    }

    @Test
    void of_shouldCloseTheView_whenTheClientIsGone() {
        final ClientView view = mock(ClientView.class);
        when(player.clientView()).thenReturn(view);

        WorldLoopExtension.runInPass(() -> Disconnection.of(player));

        final InOrder order = inOrder(player, view);
        order.verify(player).setClient(null);
        order.verify(view).close();
    }

    @Nested
    class StoreAndDelete {
        @Test
        void storeAndDelete_shouldReleaseAndUnregister_afterTheWriteBehindSaveCommitted() {
            registerChanged();
            final boolean loadedUntilCommitted = WorldLoopExtension.callInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
                return WorldPartition.loadedCharacters().find(characterId).isPresent();
            });
            WorldLoopExtension.runInPass(() -> {});

            assertThat(loadedUntilCommitted).isTrue();
            assertThat(written).containsExactly(2);
            assertThat(loaded()).isFalse();
            assertThat(registered()).isFalse();
        }

        @Test
        void storeAndDelete_shouldTakeThePlayerOutOfTheWorldBeforeTheSave_andDropItsMemoryAfterTheCommit() {
            when(player.isOnline()).thenReturn(true);
            final Queue<Runnable> writes = queuedWrites();
            registerChanged();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
            });

            verify(player).leaveWorld();
            verify(player, never()).deleteMe();

            runWrites(writes);

            assertThat(written).containsExactly(2);
            verify(player).deleteMe();
            assertThat(loaded()).isFalse();
        }

        @Test
        void storeAndDelete_shouldSaveAgainBeforeTheRelease_whenMemoryChangedWhileTheLogoutSaveWasInFlight() {
            final Queue<Runnable> writes = queuedWrites();
            final int[] level = {2};
            registerChanged(characterId, player, () -> level[0]);
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
            });

            WorldLoopExtension.runInPass(() -> level[0] = 3);
            runWrites(writes);
            final boolean loadedAfterTheFirstCommit = loaded();
            runWrites(writes);

            assertThat(loadedAfterTheFirstCommit).isTrue();
            assertThat(written).containsExactly(2, 3);
            assertThat(loaded()).isFalse();
            assertThat(registered()).isFalse();
        }

        @Test
        void storeAndDelete_shouldWriteNothingAfterTheRelease_whenASecondLogoutReleasedThePlayerFirst() {
            when(player.hasLeftWorld()).thenReturn(true);
            final Queue<Runnable> writes = queuedWrites();
            final Map<String, Integer> memory = new HashMap<>(Map.of("level", 2));
            doAnswer(invocation -> {
                        memory.clear();
                        return null;
                    })
                    .when(player)
                    .deleteMe();
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                    .register(CharacterAggregate.builder()
                            .id(characterId)
                            .player(player)
                            .parts(List.of(new AggregatePart<>(
                                    "test_rows",
                                    Map.of("level", 1),
                                    () -> Map.copyOf(memory),
                                    new RowWriter(),
                                    held -> Map.of("level", 1))))
                            .build()));
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
                Disconnection.of(player).storeAndDelete();
                memory.put("level", 3);
            });

            while (!writes.isEmpty()) {
                runWrites(writes);
            }

            assertThat(written).containsExactly(2, 3);
            assertThat(deleted).isEmpty();
            assertThat(loaded()).isFalse();
            assertThat(registered()).isFalse();
        }

        @Test
        void storeAndDelete_shouldLeaveTheAggregateOfANewerPlayerRegistered() {
            final Player reloaded = mock(Player.class);
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                    .register(CharacterAggregate.builder()
                            .id(characterId)
                            .player(reloaded)
                            .parts(List.of())
                            .build()));

            WorldLoopExtension.runInPass(() -> Disconnection.of(player).storeAndDelete());

            assertThat(registered()).isTrue();
        }

        @Test
        void storeAndDelete_shouldKeepThePlayerLoadedOutOfTheWorldAndTryAgain_whenTheWriteBehindSaveFails() {
            when(player.isOnline()).thenReturn(true);
            registerChanged();
            writeFailures = 1;
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
            });
            WorldLoopExtension.runInPass(() -> {});

            assertThat(loaded()).isTrue();
            assertThat(registered()).isTrue();
            assertThat(saveFailures()).isEqualTo(1);
            verify(player, never()).deleteMe();

            WorldLoopExtension.passAfter(FIRST_PAUSE);
            WorldLoopExtension.runInPass(() -> {});

            assertThat(written).containsExactly(2);
            assertThat(loaded()).isFalse();
            verify(player).leaveWorld();
            verify(player).deleteMe();
        }

        /** A login of the character waits for the release. */
        @Test
        void storeAndDelete_shouldReleaseThePlayerWithTheFirstSaveOfItsMoveThatCommits() {
            final UUID traderId = EntityIds.next();
            registerChanged();
            registerChanged(traderId, mock(Player.class), 3);
            writeFailures = 3;
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                WorldPartition.writeBehind().link(List.of(characterId, traderId), List.of());
                Disconnection.of(player).storeAndDelete();
            });
            WorldLoopExtension.runInPass(() -> {});
            for (int pause : List.of(1, 2)) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(pause));
                WorldLoopExtension.runInPass(() -> {});
            }
            assertThat(writeFailures).isZero();
            assertThat(loaded()).isTrue();

            WorldLoopExtension.passAfter(Duration.ofSeconds(4));
            WorldLoopExtension.runInPass(() -> {});

            assertThat(written).containsExactlyInAnyOrder(2, 3);
            assertThat(loaded()).isFalse();
        }

        @Test
        void storeAndDelete_shouldWaitForTheValueTransactionInFlight() {
            registerChanged();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(characterId);
                Disconnection.of(player).storeAndDelete();
            });
            final List<Integer> writtenWhileInFlight = List.copyOf(written);

            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(characterId));

            assertThat(writtenWhileInFlight).isEmpty();
            assertThat(written).containsExactly(2);
        }

        @Test
        void storeAndDelete_shouldKeepOneRetryChain_whenThePlayerLogsOutAgainWhileItsSaveIsRetried() {
            registerChanged();
            writeFailures = Integer.MAX_VALUE;
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
                Disconnection.of(player).storeAndDelete();
            });
            WorldLoopExtension.runInPass(() -> {});

            assertThat(writeAttempts).isEqualTo(1);

            WorldLoopExtension.passAfter(FIRST_PAUSE);
            WorldLoopExtension.runInPass(() -> {});

            assertThat(loaded()).isTrue();
            assertThat(writeAttempts).isEqualTo(2);
            assertThat(saveFailures()).isEqualTo(2);
        }

        @Test
        void storeAndDelete_shouldSaveANewlyLoadedPlayer_whenTheSaveOfAnOldPlayerIsStillRetried() {
            final Player reloaded = mock(Player.class);
            when(reloaded.getObjectId()).thenReturn(HANDLE);
            registerChanged();
            writeFailures = 1;
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
            });
            WorldLoopExtension.runInPass(() -> {});
            registerChanged(characterId, reloaded, 3);

            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, reloaded);
                Disconnection.of(reloaded).storeAndDelete();
            });
            WorldLoopExtension.runInPass(() -> {});

            assertThat(written).containsExactly(3);
        }

        @Test
        void storeAndDelete_shouldTakeThePlayerOutWithoutASave_whenTheCharacterWasNeverStored() {
            when(ids.findId(HANDLE)).thenReturn(Optional.empty());
            when(player.isOnline()).thenReturn(true);
            registerChanged();

            WorldLoopExtension.runInPass(() -> Disconnection.of(player).storeAndDelete());
            WorldLoopExtension.runInPass(() -> {});

            assertThat(written).isEmpty();
            verify(player).deleteMe();
        }
    }

    @Nested
    class DeleteSavedWith {
        private final int memberHandle = HANDLE + 1;
        private final UUID memberId = EntityIds.next();
        private final Player member = mock(Player.class);
        // The offline play group: a member saves a row for it while the group exists.
        private final Set<Player> group = new HashSet<>();

        @BeforeEach
        void formTheGroup() {
            when(member.getObjectId()).thenReturn(memberHandle);
            when(ids.findId(memberHandle)).thenReturn(Optional.of(memberId));
            when(player.isOnline()).thenReturn(true);
            when(member.isOnline()).thenReturn(true);
            doAnswer(invocation -> {
                        group.clear();
                        return null;
                    })
                    .when(player)
                    .deleteMe();
            group.add(player);
            group.add(member);
            registerGrouped(characterId, player, 1);
            registerGrouped(memberId, member, 2);
        }

        private void registerGrouped(UUID id, Player owner, int row) {
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                    .register(CharacterAggregate.builder()
                            .id(id)
                            .player(owner)
                            .parts(List.of(new AggregatePart<>(
                                    "test_group",
                                    Map.<String, Integer>of(),
                                    () -> group.contains(owner) ? Map.of("group", row) : Map.of(),
                                    new RowWriter(),
                                    held -> Map.of())))
                            .build()));
        }

        @Test
        void deleteSavedWith_shouldWriteNothing_soTheGroupSavedBeforeSurvivesItsLeaderLeaving() {
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().saveAll(() -> {
                Disconnection.of(player).deleteSavedWith(ServerClosed.INSTANCE);
                Disconnection.of(member).deleteSavedWith(ServerClosed.INSTANCE);
            }));
            WorldLoopExtension.runInPass(() -> {});
            WorldLoopExtension.passAfter(Duration.ofSeconds(31));

            assertThat(written).containsExactlyInAnyOrder(1, 2);
            assertThat(deleted).isEmpty();
            verify(member).deleteMe();
            assertThat(registered()).isFalse();
        }
    }

    @Nested
    class DeleteSaveRetried {
        @Test
        void deleteSaveRetried_shouldReleaseAPlayerWhoseSaveIsRetried_andEndItsRetries() {
            when(player.isOnline()).thenReturn(true);
            registerChanged();
            writeFailures = 1;
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
            });
            WorldLoopExtension.runInPass(() -> {});

            WorldLoopExtension.runInPass(Disconnection::deleteSaveRetried);
            WorldLoopExtension.passAfter(FIRST_PAUSE);
            WorldLoopExtension.runInPass(() -> {});

            assertThat(loaded()).isFalse();
            assertThat(registered()).isFalse();
            verify(player).deleteMe();
            assertThat(writeAttempts).isEqualTo(1);
        }
    }

    @Nested
    class OnDisconnection {
        @Test
        void onDisconnection_shouldSaveThePlayer_onTheWorldLoop() {
            when(player.canLogout()).thenReturn(true);
            registerChanged();

            WorldLoopExtension.runInPass(() -> Disconnection.of(player).onDisconnection());
            WorldLoopExtension.runInPass(() -> {});

            assertThat(written).containsExactly(2);
        }

        @Test
        void onDisconnection_shouldSaveThePlayerAfterTheCombatDelay_whenTheQuestionWhetherItMayLeaveFails() {
            when(player.canLogout()).thenThrow(new IllegalStateException("the zone"));
            when(player.isOnline()).thenReturn(true);
            registerChanged();

            WorldLoopExtension.runInPass(() -> Disconnection.of(player).onDisconnection());
            verify(player, never()).leaveWorld();

            WorldLoopExtension.passAfter(Duration.ofMillis(AttackStanceTaskManager.COMBAT_TIME));
            WorldLoopExtension.runInPass(() -> {});
            verify(player).leaveWorld();
            assertThat(written).containsExactly(2);
        }

        @ParameterizedTest(name = "on the way: {0}")
        @ValueSource(booleans = {true, false})
        void onDisconnection_shouldEndTheTeleport_ofWhoStays(boolean teleporting) {
            when(player.canLogout()).thenReturn(false);
            when(player.isTeleporting()).thenReturn(teleporting);

            WorldLoopExtension.runInPass(() -> Disconnection.of(player).onDisconnection());

            verify(player, times(teleporting ? 1 : 0)).onTeleported();
            verify(player, never()).leaveWorld();
        }

        /** A lost line takes the connections of hundreds who fight in one place, and the time of all of them ends together. */
        @Test
        void onDisconnection_shouldHoldUpNobodyElse_whenTheTimeOfAWholeCrowdEnds() {
            final long exitMillis = 8;
            final long[] spent = new long[1];
            final Set<Player> gone = new HashSet<>();
            final List<Player> fighters = IntStream.range(0, 300)
                    .mapToObj(_ -> fighterWhoseExitTakes(exitMillis, spent, gone))
                    .toList();
            final Lateness others = new Lateness();
            final MassWork previous =
                    MassWork.swap(new MassWork(() -> Duration.ofMillis(spent[0]).toNanos()));
            try {
                WorldLoopExtension.runInPass(() ->
                        fighters.forEach(fighter -> Disconnection.of(fighter).onDisconnection()));
                assertThat(gone).isEmpty();
                WorldLoopExtension.passAfter(Duration.ofMillis(AttackStanceTaskManager.COMBAT_TIME - 1));
                WorldLoopExtension.runInPass(others::next);

                long pass = 1;
                long longest = 0;
                for (int i = 0; (i < 10_000) && (gone.size() < fighters.size()); i++) {
                    final long before = spent[0];
                    WorldLoopExtension.passAfter(Duration.ofMillis(pass));
                    longest = Math.max(longest, spent[0] - before);
                    // As on a server: the next pass begins when this one is over.
                    pass = Math.max(1, spent[0] - before);
                }

                assertThat(gone).hasSameSizeAs(fighters);
                assertThat(longest).as("the longest pass, ms").isLessThanOrEqualTo(50);
                assertThat(others.most)
                        .as("a timer of somebody else is late, ms")
                        .isLessThanOrEqualTo(100);
            } finally {
                MassWork.swap(previous);
            }
        }

        private static Player fighterWhoseExitTakes(long millis, long[] spent, Set<Player> gone) {
            final Player fighter = mock(Player.class);
            when(fighter.clientView()).thenReturn(mock(ClientView.class));
            when(fighter.isOnline()).thenReturn(true);
            when(fighter.deleteMe()).thenAnswer(_ -> {
                spent[0] += millis;
                return gone.add(fighter);
            });
            return fighter;
        }

        /** Of a timer that comes back every 20 ms. */
        private static final class Lateness {
            private static final long PERIOD_MILLIS = 20;
            private long most;

            private void next() {
                final long due = WorldPartition.loop().gameNow() + PERIOD_MILLIS;
                WorldPartition.loop()
                        .schedule(
                                () -> {
                                    most = Math.max(most, WorldPartition.loop().gameNow() - due);
                                    next();
                                },
                                PERIOD_MILLIS,
                                TimeUnit.MILLISECONDS);
            }
        }

        @Test
        void onDisconnection_shouldNotSaveThePlayer_offTheWorldLoop() {
            when(player.canLogout()).thenReturn(true);
            registerChanged();

            Disconnection.of(player).onDisconnection();
            WorldLoopExtension.runInPass(() -> {});

            assertThat(written).isEmpty();
        }
    }

    @Nested
    class ThrowOut {
        private final GameClient client = mock(GameClient.class);
        private final Session session = mock(Session.class);

        @BeforeEach
        void connect() {
            when(player.getClient()).thenReturn(client);
            when(player.clientView()).thenReturn(mock(ClientView.class));
            when(player.isOnline()).thenReturn(true);
            when(client.session()).thenReturn(session);
            when(client.port()).thenReturn(mock(ClientPort.class));
            registerChanged();
        }

        @Test
        void throwOut_shouldEndTheConnectionAtOnce_andTakeTheCharacterOutInItsTurn() {
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> Disconnection.throwOut(player));

                verify(session).holdForGood();
                verify(client.port()).emitAndClose(WorldLeft.INSTANCE);
                verify(player, never()).leaveWorld();

                others.end();
            }
            WorldLoopExtension.runInPass(() -> {});

            verify(player).leaveWorld();
            assertThat(written).containsExactly(2);
        }

        /** The end of the connection comes to the queue as well, and for a fighter it would begin its 15 seconds. */
        @ParameterizedTest(name = "in a fight: {0}")
        @ValueSource(booleans = {true, false})
        void throwOut_shouldLeaveAndSaveOnce_whenTheConnectionHasEndedBeforeItsTurn(boolean fights) {
            leavesOnce();
            when(player.canLogout()).thenReturn(!fights);
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    Disconnection.throwOut(player);
                    // As GameClient.onDisconnection does.
                    MassWork.run(
                            MassWork.Kind.PLAYER, () -> Disconnection.of(client).onDisconnection());
                });
                others.end();
            }
            WorldLoopExtension.runInPass(() -> {});
            WorldLoopExtension.passAfter(Duration.ofMillis(AttackStanceTaskManager.COMBAT_TIME));
            WorldLoopExtension.runInPass(() -> {});

            hasLeftOnce();
        }

        /** A ban of the account and one of the address, or a ban of a fighter whose 15 seconds are over. */
        @Test
        void throwOut_shouldLeaveAndSaveOnce_whenItAlreadyWaitsForItsExit() {
            leavesOnce();
            when(player.canLogout()).thenReturn(false);
            WorldLoopExtension.runInPass(() -> Disconnection.of(player).onDisconnection());
            WorldLoopExtension.passAfter(Duration.ofMillis(AttackStanceTaskManager.COMBAT_TIME - 1));
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.passAfter(Duration.ofMillis(1));
                WorldLoopExtension.runInPass(() -> {
                    Disconnection.throwOut(player);
                    Disconnection.throwOut(player);
                });
                verify(player, never()).leaveWorld();

                others.end();
            }
            WorldLoopExtension.runInPass(() -> {});
            WorldLoopExtension.runInPass(() -> {});

            hasLeftOnce();
        }

        private void leavesOnce() {
            final boolean[] online = {true};
            final boolean[] left = new boolean[1];
            final boolean[] linked = {true};
            when(client.getPlayer()).thenAnswer(_ -> linked[0] ? player : null);
            doAnswer(_ -> {
                        linked[0] = false;
                        return null;
                    })
                    .when(client)
                    .setPlayer(null);
            when(player.isOnline()).thenAnswer(_ -> online[0]);
            when(player.hasLeftWorld()).thenAnswer(_ -> left[0]);
            doAnswer(_ -> {
                        online[0] = false;
                        left[0] = true;
                        return null;
                    })
                    .when(player)
                    .leaveWorld();
            when(player.deleteMe()).thenAnswer(_ -> {
                left[0] = false;
                return true;
            });
        }

        private void hasLeftOnce() {
            verify(player).leaveWorld();
            verify(player).deleteMe();
            assertThat(written).containsExactly(2);
            assertThat(registered()).isFalse();
        }

        /** A server that stops waits for nobody's turn. */
        @Test
        void throwOut_shouldSaveWhoStillWaits_whenTheServerStops() {
            try (BusyMassWork _ = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> Disconnection.throwOut(player));

                WorldLoopExtension.runInPass(() -> MassWork.finish());
                WorldLoopExtension.runInPass(() -> {});

                verify(player).leaveWorld();
                assertThat(written).containsExactly(2);
            }
        }
    }

    @Nested
    class Drop {
        /** In a fight the character stays for 15 seconds, however its connection ended. */
        @ParameterizedTest(name = "may leave: {0}")
        @ValueSource(booleans = {true, false})
        void dropWith_shouldLeaveAFighterInTheWorld_untilTheTimeOfALostConnection(boolean mayLeave) {
            when(player.canLogout()).thenReturn(mayLeave);
            when(player.clientView()).thenReturn(mock(ClientView.class));
            when(player.isOnline()).thenReturn(true);
            registerChanged();

            WorldLoopExtension.runInPass(() -> Disconnection.of(player).dropWith(WorldLeft.INSTANCE));
            WorldLoopExtension.runInPass(() -> {});
            final int atOnce = written.size();
            WorldLoopExtension.passAfter(Duration.ofSeconds(15));
            WorldLoopExtension.runInPass(() -> {});

            assertThat(List.of(atOnce, written.size())).containsExactly(mayLeave ? 1 : 0, 1);
        }
    }

    @Nested
    class Of {
        @Test
        void of_shouldStopThePlayersTasks_onTheWorldLoop() {
            WorldLoopExtension.runInPass(() -> Disconnection.of(player));

            verify(player).stopAllTasks();
        }

        @Test
        void of_shouldTouchNoWorldState_offTheWorldLoop() {
            Disconnection.of(player);

            verify(player, never()).stopAllTasks();
        }
    }
}
