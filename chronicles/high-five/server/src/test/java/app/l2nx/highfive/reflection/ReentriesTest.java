/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTime;
import app.l2nx.highfive.reflection.repository.CharacterInstanceTimeRepository;
import app.l2nx.highfive.reflection.repository.ReentryTable;
import java.time.DayOfWeek;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
