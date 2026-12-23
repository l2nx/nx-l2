/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTime;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTimeRepository;
import app.l2nx.highfive.reflection.repository.ReentryTable;
import java.time.DayOfWeek;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ReentriesTest {
    private static final UUID CHARACTER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");
    private static final Instant AHEAD = WorldLoopExtension.WALL_START.plusSeconds(3_600);
    private static final Instant ENDED = WorldLoopExtension.WALL_START.minusSeconds(60);
    private static final int CAVERNS = 80;
    private static final int TOMB = 81;

    private final CharacterInstanceTimeRepository times = mock(CharacterInstanceTimeRepository.class);
    private final ReentryTable table = new ReentryTable(times);
    private final Reentries reentries = new Reentries(table, times);
    private final Player player = mock(Player.class);

    private static CharacterInstanceTime row(int templateId, Instant reenterAt) {
        return CharacterInstanceTime.builder()
                .id(new CharacterInstanceTime.Key(CHARACTER_ID, templateId))
                .reenterAt(reenterAt)
                .build();
    }

    @BeforeEach
    void setUp() {
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
    }

    private void load(CharacterInstanceTime... rows) {
        when(times.findAllByCharacterIds(List.of(CHARACTER_ID))).thenReturn(List.of(rows));
        reentries.loaded(player, SavedRows.read(List.of(table), CHARACTER_ID));
    }

    @Nested
    class Loaded {
        @Test
        void loaded_shouldKeepTheLocksAhead_andDropTheEndedOnes() {
            WorldLoopExtension.runInPass(() -> {
                load(row(CAVERNS, AHEAD), row(TOMB, ENDED));

                assertThat(Reentries.lockedUntil(player, CAVERNS)).isEqualTo(AHEAD.toEpochMilli());
                assertThat(Reentries.lockedUntil(player, TOMB)).isEqualTo(Reentries.NOT_LOCKED);
            });
        }
    }

    @Nested
    class Rows {
        @Test
        void rows_shouldCarryTheLocksOfMemory() {
            WorldLoopExtension.runInPass(() -> {
                load(row(CAVERNS, AHEAD));
                Reentries.lock(player, TOMB, AHEAD.toEpochMilli());
                Reentries.unlock(player, CAVERNS);

                assertThat(table.rows(player)).containsExactly(row(TOMB, AHEAD));
            });
        }
    }

    @Nested
    class LocksOf {
        @Test
        void locksOf_shouldLetTheCallerUnlock_whileItWalksThem() {
            WorldLoopExtension.runInPass(() -> {
                load(row(CAVERNS, AHEAD), row(TOMB, AHEAD));

                Reentries.locksOf(player).keySet().forEach(templateId -> Reentries.unlock(player, templateId));

                assertThat(Reentries.locksOf(player)).isEmpty();
            });
        }

        @Test
        void locksOf_shouldBeReadOnly() {
            WorldLoopExtension.runInPass(() -> {
                load(row(CAVERNS, AHEAD));
                final Map<Integer, Long> actual = Reentries.locksOf(player);

                assertThatThrownBy(() -> actual.remove(CAVERNS)).isInstanceOf(UnsupportedOperationException.class);
            });
        }
    }

    @Nested
    class LockAll {
        private static final int HANDLE = 1;
        private static final int HANDLE_OF_THE_ONE_WHO_LEFT = 2;

        @Test
        void lockAll_shouldLockForWhoHasLeftTheGameToo_andTellWhoIsThere() {
            when(player.getObjectId()).thenReturn(HANDLE);
            final UUID left = UUID.fromString("0190a1b2-0000-7000-8000-000000000002");
            final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
            doAnswer(call -> {
                        if (call.<Integer>getArgument(0) == HANDLE) {
                            call.<Consumer<Player>>getArgument(1).accept(player);
                        } else {
                            call.<Consumer<UUID>>getArgument(2).accept(left);
                        }
                        return null;
                    })
                    .when(persistence)
                    .applyToCharacter(anyInt(), any(), any());
            final Instance instance = mock(Instance.class);
            when(instance.getTemplateId()).thenReturn(TOMB);
            when(instance.getReenterData()).thenReturn(List.of(new InstanceReenterTimeHolder(null, 6, 30)));
            final Instant nextMorning = Instant.parse("2026-01-06T06:30:00Z");

            try (MockedStatic<PlayerPersistenceManager> persistences = mockStatic(PlayerPersistenceManager.class);
                    MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
                    MockedStatic<World> world = mockStatic(World.class)) {
                persistences.when(PlayerPersistenceManager::getInstance).thenReturn(persistence);
                final InstanceManager manager = mock(InstanceManager.class);
                when(manager.getInstanceIdName(TOMB)).thenReturn("Tomb");
                managers.when(InstanceManager::getInstance).thenReturn(manager);
                world.when(() -> World.getPlayer(HANDLE)).thenReturn(player);

                WorldLoopExtension.runInPass(() -> {
                    load();
                    final InstanceWorld run = new InstanceWorld();
                    run.setInstance(instance);
                    run.addAllowed(playerWith(HANDLE));
                    run.addAllowed(playerWith(HANDLE_OF_THE_ONE_WHO_LEFT));

                    Reentries.lockAll(run);
                    // The end of the run after the death of its boss.
                    Reentries.lockAll(run);

                    assertThat(Reentries.lockedUntil(player, TOMB)).isEqualTo(nextMorning.toEpochMilli());
                });
            }

            verify(times, times(2)).upsert(left, TOMB, nextMorning);
            verify(player).tell(any(MessageShown.class));
        }

        private Player playerWith(int handle) {
            final Player member = mock(Player.class);
            when(member.getObjectId()).thenReturn(handle);
            return member;
        }
    }

    @Nested
    class DeleteEnded {
        @Test
        void deleteEnded_shouldDeleteTheRowsOfAllCharacters() {
            WorldLoopExtension.runInPass(() -> reentries.deleteEnded(ENDED));

            verify(times).deleteExpired(ENDED);
        }
    }

    @Nested
    class NextReset {
        // The clock stands at noon of Monday, 5 January 2026, UTC.
        @ParameterizedTest(name = "{0} {1}:{2}")
        @CsvSource(
                nullValues = "daily",
                value = {
                    "MONDAY,     6, 30, 2026-01-12T06:30:00Z",
                    "MONDAY,    12,  0, 2026-01-12T12:00:00Z",
                    "MONDAY,    18,  0, 2026-01-05T18:00:00Z",
                    "TUESDAY,    6, 30, 2026-01-06T06:30:00Z",
                    "WEDNESDAY,  6, 30, 2026-01-07T06:30:00Z",
                    "THURSDAY,   6, 30, 2026-01-08T06:30:00Z",
                    "FRIDAY,     6, 30, 2026-01-09T06:30:00Z",
                    "SATURDAY,   6, 30, 2026-01-10T06:30:00Z",
                    "SUNDAY,     6, 30, 2026-01-11T06:30:00Z",
                    "SUNDAY,    18,  0, 2026-01-11T18:00:00Z",
                    "daily,      6, 30, 2026-01-06T06:30:00Z",
                    "daily,     18,  0, 2026-01-05T18:00:00Z"
                })
        void nextReset_shouldBeTheFirstOneAhead(DayOfWeek day, int hour, int minute, Instant expected) {
            final long actual = Reentries.nextReset(new InstanceReenterTimeHolder(day, hour, minute));

            assertThat(Instant.ofEpochMilli(actual)).isEqualTo(expected);
        }
    }
}
