/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static app.l2nx.highfive.entity.zone.ZoneTestObjects.characterId;
import static app.l2nx.highfive.entity.zone.ZoneTestObjects.player;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.LateLeavers;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneTestObjects;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.GrandBossManager;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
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
class BossZoneTest {
    private final Player first = player(268_500_003);
    private final Player second = player(268_500_001);
    private final Player third = player(268_500_002);

    static BossZone bossZone() {
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<GrandBossManager> manager = mockStatic(GrandBossManager.class)) {
                manager.when(GrandBossManager::getInstance).thenReturn(mock(GrandBossManager.class));
                final BossZone zone = new BossZone(70_201);
                zone.setZone(ZoneTestObjects.boxAroundOrigin());
                zone.setParameter("oustX", "1000");
                zone.setParameter("oustY", "2000");
                zone.setParameter("oustZ", "-300");
                return zone;
            }
        });
    }

    @Nested
    class GetAllowedPlayers {
        @Test
        void getAllowedPlayers_shouldBeAReadOnlySnapshotInAdmissionOrder() {
            final BossZone zone = bossZone();

            final List<UUID> actual = WorldLoopExtension.callInPass(() -> {
                zone.allowPlayerEntry(first, 60);
                zone.allowPlayerEntry(second, 60);
                zone.allowPlayerEntry(third, 60);
                zone.allowPlayerEntry(first, 60);
                final List<UUID> snapshot = zone.getAllowedPlayers();
                zone.removePlayer(second);
                return snapshot;
            });

            assertThat(actual)
                    .containsExactly(characterId(268_500_003), characterId(268_500_001), characterId(268_500_002));
            assertThatThrownBy(() -> actual.add(characterId(1))).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void setAllowedPlayers_shouldReplaceTheEntrantsInTheGivenOrder() {
            final BossZone zone = bossZone();

            final List<UUID> entrants = List.of(characterId(7), characterId(5), characterId(6));

            final List<UUID> actual = WorldLoopExtension.callInPass(() -> {
                zone.allowPlayerEntry(first, 60);
                zone.setAllowedPlayers(entrants);
                return zone.getAllowedPlayers();
            });

            assertThat(actual).containsExactlyElementsOf(entrants);
        }
    }

    /** Asked before the character is in the world and once more when it is there: both times the answer is the same. */
    @Nested
    class WayOutAtEntry {
        private static final Duration TIME_TO_COME_BACK = Duration.ofMinutes(30);

        @Test
        void wayOutAtEntry_shouldStayTheSame_whenWhoComesBackInTimeHasEntered() {
            final BossZone zone = bossZone();

            try (MockedStatic<WorldLoader> loader = mockStatic(WorldLoader.class)) {
                WorldLoopExtension.runInPass(() -> {
                    serverUpFor(loader, TIME_TO_COME_BACK.plusMinutes(1));
                    loseTheConnectionInside(zone);

                    assertThat(zone.wayOutAtEntry(first)).isNull();
                    zone.revalidateInZone(first);
                    assertThat(zone.wayOutAtEntry(first)).isNull();
                });
            }

            verify(first, never()).teleToLocation(anyInt(), anyInt(), anyInt());
        }

        @Test
        void revalidateInZone_shouldOustAndForgetTheTime_whenWhoComesBackIsTooLate(ManualGameClock clock) {
            final BossZone zone = bossZone();

            try (MockedStatic<WorldLoader> loader = mockStatic(WorldLoader.class)) {
                WorldLoopExtension.runInPass(() -> loseTheConnectionInside(zone));
                clock.advance(TIME_TO_COME_BACK.plusMinutes(1));
                WorldLoopExtension.runInPass(() -> {
                    assertThat(zone.wayOutAtEntry(first)).isEqualTo(new Location(1_000, 2_000, -300));
                    zone.revalidateInZone(first);
                    assertThat(zone.getAllowedPlayers()).isEmpty();

                    // Only for one on the list without a time does the start of the server count: a time left behind
                    // would still close the lair to it.
                    zone.setAllowedPlayers(List.of(first.getCharacterId()));
                    serverUpFor(loader, Duration.ZERO);
                    assertThat(zone.wayOutAtEntry(first)).isNull();
                });
            }

            verify(first).teleToLocation(1000, 2000, -300);
        }

        private void loseTheConnectionInside(BossZone zone) {
            zone.setParameter("InvadeTime", String.valueOf(TIME_TO_COME_BACK.toMillis()));
            zone.allowPlayerEntry(first, 60);
            zone.revalidateInZone(first);
            when(first.isOnline()).thenReturn(false);
            zone.removeCharacter(first);
            when(first.isOnline()).thenReturn(true);
        }

        private static void serverUpFor(MockedStatic<WorldLoader> loader, Duration time) {
            loader.when(WorldLoader::getStartTime).thenReturn(ClockBridge.gameMillis() - time.toMillis());
        }

        @Test
        void wayOutAtEntry_shouldBeThePlaceBeforeTheLair_forWhomNobodyLetIn() {
            final BossZone zone = bossZone();

            final Location actual = WorldLoopExtension.callInPass(() -> zone.wayOutAtEntry(first));

            assertThat(actual).isEqualTo(new Location(1_000, 2_000, -300));
        }

        @Test
        void wayOutAtEntry_shouldLeaveTheEntryUnused_forWhoComesBackInTime() {
            final BossZone zone = bossZone();

            WorldLoopExtension.runInPass(() -> {
                zone.allowPlayerEntry(first, 60);
                assertThat(zone.wayOutAtEntry(first)).isNull();
                zone.revalidateInZone(first);
            });

            verify(first, never()).teleToLocation(anyInt(), anyInt(), anyInt());
        }

        @Test
        void wayOutAtEntry_shouldBeThePlaceBeforeTheLair_whenTheTimeIsOver() {
            final BossZone zone = bossZone();

            final Location actual = WorldLoopExtension.callInPass(() -> {
                zone.allowPlayerEntry(first, 0);
                return zone.wayOutAtEntry(first);
            });

            assertThat(actual).isEqualTo(new Location(1_000, 2_000, -300));
        }
    }

    @Nested
    class Enter {
        @Test
        void revalidateInZone_shouldLetAnAdmittedPlayerIn_whenTheEntryHasNotExpired() {
            final BossZone zone = bossZone();

            WorldLoopExtension.runInPass(() -> {
                zone.allowPlayerEntry(first, 60);
                zone.revalidateInZone(first);
            });

            verify(first, never()).teleToLocation(anyInt(), anyInt(), anyInt());
        }

        @Test
        void revalidateInZone_shouldOustAPlayerNotAdmitted() {
            final BossZone zone = bossZone();

            WorldLoopExtension.runInPass(() -> zone.revalidateInZone(first));

            verify(first).teleToLocation(1000, 2000, -300);
        }

        @Test
        void isPlayerAllowed_shouldOustAndAnswerFalse_whenAnotherCharacterReusesTheHandleOfAnAdmittedOne() {
            final BossZone zone = bossZone();
            final Player successor = player(first.getObjectId());
            when(successor.getCharacterId()).thenReturn(UUID.randomUUID());

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                zone.allowPlayerEntry(first, 60);
                return zone.isPlayerAllowed(successor);
            });

            assertThat(actual).isFalse();
            verify(successor).teleToLocation(1000, 2000, -300);
        }

        @Test
        void isPlayerAllowed_shouldOustAndAnswerFalse_whenThePlayerWasRemoved() {
            final BossZone zone = bossZone();

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                zone.allowPlayerEntry(first, 60);
                zone.removePlayer(first);
                return zone.isPlayerAllowed(first);
            });

            assertThat(actual).isFalse();
            verify(first).teleToLocation(1000, 2000, -300);
        }
    }

    @Nested
    class OustAllPlayers {
        @Test
        void oustAllPlayers_shouldOustEveryPlayerAndForgetTheEntrants() {
            final BossZone zone = bossZone();

            final List<UUID> actual = WorldLoopExtension.callInPass(() -> {
                zone.allowPlayerEntry(first, 60);
                zone.allowPlayerEntry(second, 60);
                zone.revalidateInZone(first);
                zone.revalidateInZone(second);
                zone.oustAllPlayers();
                return zone.getAllowedPlayers();
            });

            verify(first).teleToLocation(1000, 2000, -300);
            verify(second).teleToLocation(1000, 2000, -300);
            assertThat(actual).isEmpty();
        }

        /** Nobody else is inside. The zone keeps one that is teleported within it. A new party may be let in while the old one goes. */
        @ParameterizedTest(name = "teleported within the lair: {0}, let in again meanwhile: {1}")
        @CsvSource({"false, false", "false, true", "true, false", "true, true"})
        void oustAllPlayers_shouldSendAwayWhoArrivesLater_unlessItIsLetInAgain(boolean within, boolean letIn) {
            final BossZone zone = bossZone();
            doAnswer(_ -> {
                        when(first.isTeleporting()).thenReturn(true);
                        return null;
                    })
                    .when(first)
                    .teleToLocation(1000, 2000, -300);
            WorldLoopExtension.runInPass(() -> {
                zone.allowPlayerEntry(first, 60);
                if (within) {
                    zone.revalidateInZone(first);
                }
                World.setLoading(first, true);
            });
            when(first.isTeleporting()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                zone.oustAllPlayers();
                if (letIn) {
                    zone.allowPlayerEntry(first, 60);
                }
                World.setLoading(first, false);
            });

            when(first.isTeleporting()).thenReturn(false);
            WorldLoopExtension.runInPass(() -> {
                zone.revalidateInZone(first);
                LateLeavers.arrived(first);
            });

            verify(first, times(letIn ? 0 : 1)).teleToLocation(1000, 2000, -300);
        }
    }
}
