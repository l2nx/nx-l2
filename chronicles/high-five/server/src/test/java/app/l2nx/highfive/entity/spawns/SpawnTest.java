/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.spawns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SpawnTest {
    static final int NPC_ID = 20_545;

    static NpcTemplate template() {
        final NpcTemplate template =
                new NpcTemplate(new StatSet(Map.of("id", NPC_ID, "type", "Monster", "baseHpMax", 1_000)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        return template;
    }

    static Spawn spawn() {
        try {
            return new Spawn(template());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Nested
    class OwnershipCheck {
        @Test
        void constructor_shouldNotCheckTheOwner_whenALoaderBuildsTheSpawn() {
            final Spawn spawn = spawn();

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> List.of(spawn.getX(), spawn.getZ()));

            assertThat(actual).containsExactly(0, -10_000);
        }
    }

    @Nested
    class LocationMutators {
        @Test
        void setters_shouldMoveTheSpawn_whenCalledOnTheLoop() {
            final Spawn spawn = spawn();

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                spawn.setXYZ(83_400, 147_900, -3_400);
                spawn.setHeading(16_384);
                spawn.setInstanceId(5);
                return List.of(spawn.getX(), spawn.getY(), spawn.getZ(), spawn.getHeading(), spawn.getInstanceId());
            });

            assertThat(actual).containsExactly(83_400, 147_900, -3_400, 16_384, 5);
        }

        @ParameterizedTest(name = "place of the instance {0}")
        @ValueSource(ints = {5, 0})
        void setLocation_shouldKeepTheInstance_whenThePlaceNamesAnother(int placeInstanceId) {
            final Spawn spawn = spawn();
            final Location place = new Location(1, 2, 3, 4, placeInstanceId);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                spawn.setInstanceId(7);
                spawn.setLocation(place);
                return List.of(spawn.getX(), spawn.getY(), spawn.getZ(), spawn.getHeading(), spawn.getInstanceId());
            });

            assertThat(actual).containsExactly(1, 2, 3, 4, 7);
        }
    }

    @Nested
    class Heading {
        @ParameterizedTest(name = "{0} -> random {1}, heading {2}")
        @CsvSource({"-1, true, 0", "0, false, 0", "16384, false, 16384"})
        void setHeading_shouldMarkARandomHeading_whenGivenMinusOne(int heading, boolean random, int expected) {
            final Spawn spawn = spawn();

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                spawn.setHeading(heading);
                return List.of(spawn.isRandomHeading(), spawn.getHeading());
            });

            assertThat(actual).containsExactly(random, expected);
        }

        @Test
        void setLocation_shouldClearTheRandomHeading() {
            final Spawn spawn = spawn();

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                spawn.setHeading(-1);
                spawn.setLocation(new Location(1, 2, 3, 4));
                return spawn.isRandomHeading();
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class SpawnLocation {
        @Test
        void getSpawnLocation_shouldBeNull_beforeTheFirstSpawn() {
            final Spawn spawn = spawn();

            final Location actual = WorldLoopExtension.callInPass(spawn::getSpawnLocation);

            assertThat(actual).isNull();
        }

        @Test
        void getSpawnLocation_shouldReturnACopy_whenTheCallerAdjustsIt() {
            final Spawn spawn = spawn();
            final Npc npc = StandIns.withVitals(mock(Npc.class));

            final Location actual;
            try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
                    MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class)) {
                zoneManager.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class));
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                actual = WorldLoopExtension.callInPass(() -> {
                    spawn.setXYZ(83_400, 147_900, -3_400);
                    spawn.respawnNpc(npc);
                    spawn.getSpawnLocation().setXYZ(0, 0, 0);
                    return spawn.getSpawnLocation();
                });
            }

            assertThat(actual).isEqualTo(new Location(83_400, 147_900, -3_400));
        }

        @Test
        void respawnNpc_shouldUseTheNewPlace_whenTheSpawnWasMoved() {
            final Spawn spawn = spawn();
            final Npc npc = StandIns.withVitals(mock(Npc.class));

            try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
                    MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class)) {
                zoneManager.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class));
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                WorldLoopExtension.runInPass(() -> {
                    spawn.setXYZ(83_400, 147_900, -3_400);
                    spawn.respawnNpc(npc);
                    spawn.setLocation(new Location(9_064, 253_037, -1_936));
                    spawn.respawnNpc(npc);
                    spawn.respawnNpc(npc);
                });
            }

            verify(npc).spawnMe(83_400, 147_900, -3_400);
            verify(npc, times(2)).spawnMe(9_064, 253_037, -1_936);
        }

        @ParameterizedTest(name = "heading {0}")
        @ValueSource(ints = {-1, 500})
        void respawnNpc_shouldPutAMonsterAtItsPoint_onEveryRespawn(int heading) {
            final GeoEngine geo = mock(GeoEngine.class);
            when(geo.height(anyInt(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));
            final Npc npc = StandIns.withVitals(mock(Npc.class));
            when(npc.isMonster()).thenReturn(true);
            final Spawn spawn = spawn();

            try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
                    MockedStatic<NpcData> npcs = mockStatic(NpcData.class)) {
                npcs.when(NpcData::getInstance).thenReturn(mock(NpcData.class));
                zoneManager.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class));
                WorldLoopExtension.runInPass(() -> {
                    Geo.bind(geo, null);
                    try {
                        spawn.setXYZ(83_400, 147_900, -3_400);
                        spawn.setHeading(heading);
                        spawn.respawnNpc(npc);
                        spawn.respawnNpc(npc);
                    } finally {
                        Geo.bind(null, null);
                    }
                });
            }

            verify(npc, times(2)).spawnMe(83_400, 147_900, -3_400);
            assertThat(WorldLoopExtension.callInPass(spawn::isRandomHeading)).isEqualTo(heading == -1);
            if (heading != -1) {
                verify(npc, times(2)).setHeading(heading);
            }
        }

        @Test
        void respawnNpc_shouldKeepTheInstance_whenTheSpawnHasATerritory() {
            final Spawn spawn = spawn();
            final Npc npc = StandIns.withVitals(mock(Npc.class));
            final NpcSpawnTerritory territory = mock(NpcSpawnTerritory.class);
            when(territory.getRandomPoint()).thenReturn(new Location(83_400, 147_900, -3_400));

            final List<Integer> actual;
            try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class)) {
                zoneManager.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class));
                actual = WorldLoopExtension.callInPass(() -> {
                    spawn.setInstanceId(7);
                    spawn.setSpawnTerritory(territory);
                    spawn.respawnNpc(npc);
                    return List.of(spawn.getX(), spawn.getY(), spawn.getZ(), spawn.getInstanceId());
                });
            }

            assertThat(actual).containsExactly(83_400, 147_900, -3_400, 7);
        }
    }

    @Nested
    class Equality {
        @Test
        void equals_shouldCompareByIdentity_whenTwoSpawnsShareALocation() {
            final Spawn first = spawn();
            final Spawn second = spawn();

            assertThat(first).isNotEqualTo(second).isEqualTo(first);
            assertThat(first.hashCode()).isNotEqualTo(second.hashCode());
        }

        @Test
        void hashCode_shouldKeepTheSpawnInAHashSet_whenTheSpawnMoves() {
            final Spawn spawn = spawn();
            final Set<Spawn> spawns = new HashSet<>();
            spawns.add(spawn);

            WorldLoopExtension.runInPass(() -> spawn.setXYZ(83_400, 147_900, -3_400));

            assertThat(spawns.remove(spawn)).isTrue();
        }
    }

    @Nested
    class RespawnDelay {
        @Test
        void setRespawnDelay_shouldStoreBoundsInMilliseconds() {
            final Spawn spawn = spawn();

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                spawn.setRespawnDelay(60, 10);
                return List.of(
                        spawn.getRespawnMinDelay(),
                        spawn.getRespawnMaxDelay(),
                        spawn.getRespawnDelay(),
                        spawn.hasRespawnRandom());
            });

            assertThat(actual).containsExactly(50_000, 70_000, 60_000, true);
        }
    }

    @Nested
    class SpawnedNpcs {
        @Test
        void getLastSpawn_shouldBeNull_whenNothingSpawned() {
            final Spawn spawn = spawn();

            assertThat(WorldLoopExtension.callInPass(spawn::getLastSpawn)).isNull();
        }
    }

    @Nested
    class ToString {
        @Test
        void toString_shouldReadFieldsOnly_whenCalledOffTheLoop() {
            final Spawn spawn = spawn();

            final String actual = spawn.toString();

            assertThat(actual).isEqualTo("Spawn ID: 20545 X: 0 Y: 0 Z: -10000 Heading: 0");
        }
    }
}
