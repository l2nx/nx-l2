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

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.residence.model.SiegableClanHallState;
import app.l2nx.highfive.util.StatSet;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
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
    class SiegeDate {
        @Test
        void getSiegeDate_shouldHandOutACopy() {
            final long siegeAt = NEXT_SIEGE.plusSeconds(86_400).toEpochMilli();

            final long actual = WorldLoopExtension.callInPass(() -> {
                final SiegableHall hall = new SiegableHall(hallOwnedBy(0), List.of());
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
                final SiegableHall hall = new SiegableHall(hallOwnedBy(0), List.of());
                hall.setNextSiegeDate(siegeAt);
                return List.of(hall.getSiegeDate().getTimeInMillis(), hall.getNextSiegeTime());
            });

            assertThat(actual).containsExactly(siegeAt, siegeAt);
        }
    }

    @Nested
    class ReleaseUnloadedOwner {
        @Test
        void releaseUnloadedOwner_shouldFreeHallAndStoreNoOwner_whenOwnerClanIsNotLoaded() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final SiegableHall hall = new SiegableHall(hallOwnedBy(UNLOADED_CLAN), List.of());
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
                final SiegableHall hall = new SiegableHall(hallOwnedBy(LOADED_CLAN), List.of());
                hall.releaseUnloadedOwner();
                return List.of(hall.getOwnerId(), hall.isFree());
            });

            assertThat(actual).containsExactly(LOADED_CLAN, false);
            verify(loadedClan).setHideoutId(HALL);
        }
    }
}
