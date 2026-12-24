/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.residence.model.SiegableClanHallState;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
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
class SiegableHallTest {
    private static final int HALL = 21;
    private static final int LOADED_CLAN = 268_435_457;
    private static final int UNLOADED_CLAN = 268_435_456;
    private static final Instant NEXT_SIEGE = ClockBridgeExtension.WALL_START.plusSeconds(7 * 86_400);

    private final Clan loadedClan = mock(Clan.class);

    private MockedStatic<ClanTable> clanTable;

    @BeforeEach
    void bindBridges() {
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(LOADED_CLAN)).thenReturn(loadedClan);
        clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
    }

    @AfterEach
    void releaseClanTable() {
        clanTable.close();
    }

    private static StatSet hallOwnedBy(int ownerId) {
        final StatSet set = new StatSet();
        set.set("id", HALL);
        set.set("name", "Fortress of Resistance");
        set.set("ownerId", ownerId);
        set.set("desc", "Siegable hall");
        set.set("location", "Dion");
        set.set("nextSiege", NEXT_SIEGE.toEpochMilli());
        set.set("siegeLength", 3_600_000L);
        set.set("scheduleDays", 14);
        set.set("scheduleMonths", 0);
        set.set("scheduleYears", 0);
        set.set("siegeHour", 20);
        set.set("siegeMinute", 0);
        return set;
    }

    @Nested
    class Gates {
        @Test
        void spawnDoor_shouldRepairEveryGate() {
            final Door gate = mock(Door.class);

            WorldLoopExtension.runInPass(() -> {
                final SiegableHall hall = new SiegableHall(hallOwnedBy(0), null, List.of());
                hall.addDoor(gate);
                hall.spawnDoor();
            });

            verify(gate).repair();
        }
    }

    @Nested
    class SiegeDate {
        @Test
        void getSiegeDate_shouldHandOutACopy() {
            final long siegeAt = NEXT_SIEGE.plusSeconds(86_400).toEpochMilli();

            final long actual = WorldLoopExtension.callInPass(() -> {
                final SiegableHall hall = new SiegableHall(hallOwnedBy(0), null, List.of());
                hall.setNextSiegeDate(siegeAt);
                hall.getSiegeDate().setTimeInMillis(0);
                return hall.getSiegeDate().getTimeInMillis();
            });

            assertThat(actual).isEqualTo(siegeAt);
        }

        @Test
        void setNextSiegeDate_shouldReplaceTheDate() {
            final long siegeAt = NEXT_SIEGE.plusSeconds(86_400).toEpochMilli();

            final List<Long> actual = WorldLoopExtension.callInPass(() -> {
                final SiegableHall hall = new SiegableHall(hallOwnedBy(0), null, List.of());
                hall.setNextSiegeDate(siegeAt);
                return List.of(hall.getSiegeDate().getTimeInMillis(), hall.getNextSiegeTime());
            });

            assertThat(actual).containsExactly(siegeAt, siegeAt);
        }
    }

    /** The next siege of the schedule is 14 days ahead. */
    @Nested
    class LoadedDate {
        private static final Duration LENGTH = Duration.ofHours(1);

        private SiegableHall loaded(Duration untilTheSiege, Instant siegeBeganAt) {
            final StatSet set = hallOwnedBy(0);
            set.set("nextSiege", ClockBridge.wallMillis() + untilTheSiege.toMillis());
            return new SiegableHall(set, siegeBeganAt, List.of());
        }

        @ParameterizedTest(name = "{0} before the begin: kept {1}")
        @CsvSource({"PT2H, true", "PT30M, true", "PT-59M, true", "PT-61M, false"})
        void hall_shouldKeepTheDate_untilTheSiegeWouldBeOver(Duration untilTheSiege, boolean kept) {
            final List<Long> actual = WorldLoopExtension.callInPass(() -> List.of(
                    loaded(untilTheSiege, null).getNextSiegeTime(),
                    ClockBridge.wallMillis() + untilTheSiege.toMillis()));

            assertThat(actual.get(0).equals(actual.get(1))).isEqualTo(kept);
        }

        @Test
        void hall_shouldKeepTheDate_whenTheSiegeHasBegun() {
            final List<Long> actual = WorldLoopExtension.callInPass(() -> {
                final Duration untilTheSiege = Duration.ofHours(-3);
                return List.of(
                        loaded(untilTheSiege, ClockBridge.wallClock().instant()).getNextSiegeTime(),
                        ClockBridge.wallMillis() + untilTheSiege.toMillis());
            });

            assertThat(actual.get(0)).isEqualTo(actual.get(1));
        }

        @Test
        void siegeBeganAt_shouldBeStored_fromTheBeginToTheEnd() {
            final List<Instant> actual = WorldLoopExtension.callInPass(() -> {
                final SiegableHall hall = loaded(Duration.ofHours(2), null);
                final List<Instant> stored = new ArrayList<>();
                for (SiegeStatus status : List.of(
                        SiegeStatus.WAITING_BATTLE,
                        SiegeStatus.RUNNING,
                        // After a restart the clans gather again.
                        SiegeStatus.WAITING_BATTLE,
                        SiegeStatus.RUNNING,
                        SiegeStatus.REGISTERING)) {
                    hall.updateSiegeStatus(status);
                    stored.add(hall.stateRows().getFirst().siegeBeganAt());
                }
                return stored;
            });

            final Instant began = actual.get(1);
            assertThat(began).isNotNull();
            assertThat(actual).containsExactly(null, began, began, began, null);
        }

        @Test
        void siegeTimeLeft_shouldBeCountedFromTheBeginBeforeTheRestart() {
            final Duration actual = WorldLoopExtension.callInPass(() -> loaded(
                            Duration.ofMinutes(-50),
                            Instant.ofEpochMilli(ClockBridge.wallMillis()).minus(Duration.ofMinutes(45)))
                    .getSiegeTimeLeft());

            assertThat(actual).isEqualTo(LENGTH.minusMinutes(45));
        }
    }

    @Nested
    class ReleaseUnloadedOwner {
        @Test
        void releaseUnloadedOwner_shouldFreeHallAndStoreNoOwner_whenOwnerClanIsNotLoaded() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final SiegableHall hall = new SiegableHall(hallOwnedBy(UNLOADED_CLAN), null, List.of());
                hall.releaseUnloadedOwner();
                return List.of(hall.getOwnerId(), hall.isFree(), hall.stateRows());
            });

            assertThat(actual)
                    .containsExactly(
                            0,
                            true,
                            List.of(SiegableClanHallState.builder()
                                    .clanHallId(HALL)
                                    .nextSiegeAt(NEXT_SIEGE)
                                    .build()));
        }

        @Test
        void releaseUnloadedOwner_shouldKeepOwner_whenOwnerClanIsLoaded() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final SiegableHall hall = new SiegableHall(hallOwnedBy(LOADED_CLAN), null, List.of());
                hall.releaseUnloadedOwner();
                return List.of(hall.getOwnerId(), hall.isFree());
            });

            assertThat(actual).containsExactly(LOADED_CLAN, false);
            verify(loadedClan).setHideoutId(HALL);
        }
    }
}
