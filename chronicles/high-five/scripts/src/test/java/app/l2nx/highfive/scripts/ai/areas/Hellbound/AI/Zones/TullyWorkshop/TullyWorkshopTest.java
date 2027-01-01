/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TullyWorkshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TullyWorkshopTest {
    private static final int WARDEN = 22_423;
    private static final int AGENT = 32_372;
    private static final int GHOST = 32_370;
    private static final int TULLY = 25_544;
    private static final int DARION = 25_603;
    private static final int PILLAR = 18_506;
    private static final int ZELOS = 22_377;
    private static final int TEMENIR = 25_600;
    private static final Location GHOST_OF_TULLY = new Location(-14_643, 274_588, -9_040);
    private static final Location GHOST_THAT_HIDES = new Location(-11_984, 272_928, -9_040);

    // The constructor registers the script with the engine; the mock runs the real handlers without it.
    private final TullyWorkshop workshop = mock(TullyWorkshop.class, CALLS_REAL_METHODS);
    private final Player player = mock(Player.class);
    private final RaidBossSpawnManager raidBosses = mock(RaidBossSpawnManager.class);
    private final int[][] deathCount = new int[2][4];
    private final List<Npc> spawned = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<Quest> quests;

    /** The rooms of the datapack. The servant of the third one of the 8th floor stands outside its zone. */
    private enum Room {
        FLOOR_6_ROOM_1(200_012, new Location(-13_214, 278_493, -13_601), new Location(-13_312, 279_172, -13_599)),
        FLOOR_6_ROOM_2(200_013, new Location(-11_727, 280_711, -13_601), new Location(-11_696, 280_208, -13_599)),
        FLOOR_6_ROOM_3(200_014, new Location(-13_562, 280_175, -13_601), new Location(-13_008, 280_496, -13_599)),
        FLOOR_6_ROOM_4(200_015, new Location(-11_514, 278_592, -13_601), new Location(-11_984, 278_880, -13_599)),
        FLOOR_8_ROOM_1(200_016, new Location(-13_370, 278_459, -10_497), new Location(-13_312, 279_172, -10_492)),
        FLOOR_8_ROOM_2(200_017, new Location(-11_984, 280_894, -10_497), new Location(-11_696, 280_208, -10_492)),
        FLOOR_8_ROOM_3(200_018, new Location(-14_050, 280_312, -10_497), new Location(-13_008, 280_496, -10_492)),
        FLOOR_8_ROOM_4(200_019, new Location(-11_559, 278_725, -10_495), new Location(-11_984, 278_880, -10_492));

        private final int zoneId;
        private final Location servant;
        private final Location agent;

        Room(int zoneId, Location servant, Location agent) {
            this.zoneId = zoneId;
            this.servant = servant;
            this.agent = agent;
        }

        private int floor() {
            return ordinal() / 4;
        }

        private boolean holds(Location place) {
            return agent.equals(place) || ((this != FLOOR_8_ROOM_3) && servant.equals(place));
        }
    }

    @BeforeEach
    void setUp() {
        quests = mocked(Quest.class);
        quests.when(() -> Quest.addSpawn(
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        any(Boolean.class),
                        anyLong(),
                        any(Boolean.class)))
                .thenAnswer(call -> {
                    final Npc npc = npc(
                            call.getArgument(0),
                            new Location(call.getArgument(1), call.getArgument(2), call.getArgument(3)));
                    spawned.add(npc);
                    return npc;
                });
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZones(anyInt(), anyInt(), anyInt()))
                .thenAnswer(
                        call -> zonesAt(new Location(call.getArgument(0), call.getArgument(1), call.getArgument(2))));
        mocked(ZoneManager.class).when(ZoneManager::getInstance).thenReturn(zones);
        when(raidBosses.getRaidBossStatusId(DARION)).thenReturn(RaidBossStatus.ALIVE);
        mocked(RaidBossSpawnManager.class)
                .when(RaidBossSpawnManager::getInstance)
                .thenReturn(raidBosses);
        mocked(DoorData.class).when(DoorData::getInstance).thenReturn(mock(DoorData.class));
        mocked(SkillData.class).when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        mocked(Doors.class);
        mocked(Health.class);
        doNothing().when(workshop).startQuestTimer(anyString(), anyLong(), any(), any());
        ReflectionTestUtils.setField(workshop, "deathCount", deathCount);
        ReflectionTestUtils.setField(workshop, "allowServantSpawn", true);
        ReflectionTestUtils.setField(workshop, "allowAgentSpawn", true);
        ReflectionTestUtils.setField(workshop, "spawnedFollowers", new ArrayList<>());
        ReflectionTestUtils.setField(workshop, "spawnedFollowerMinions", new ArrayList<>());
    }

    @AfterEach
    void forget() {
        TullyWorkshop.postMortemSpawn.clear();
        statics.forEach(MockedStatic::close);
    }

    private <T> MockedStatic<T> mocked(Class<T> type) {
        final MockedStatic<T> mocked = mockStatic(type);
        statics.add(mocked);
        return mocked;
    }

    private static List<ZoneType> zonesAt(Location place) {
        return Stream.of(Room.values())
                .filter(room -> room.holds(place))
                .map(room -> {
                    final ZoneType zone = mock(ZoneType.class);
                    when(zone.getId()).thenReturn(room.zoneId);
                    return zone;
                })
                .toList();
    }

    private static Npc npc(int id, Location place) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(id);
        when(npc.getVariables()).thenReturn(new NpcVariables());
        when(npc.isInsideRadius3D(anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> place.getX() == call.<Integer>getArgument(0)
                        && place.getY() == call.<Integer>getArgument(1)
                        && place.getZ() == call.<Integer>getArgument(2));
        final Spawn spawn = mock(Spawn.class);
        when(spawn.getX()).thenReturn(place.getX());
        when(spawn.getY()).thenReturn(place.getY());
        when(spawn.getZ()).thenReturn(place.getZ());
        when(npc.getSpawn()).thenReturn(spawn);
        return npc;
    }

    private static Location placeOf(Npc npc) {
        final Spawn spawn = npc.getSpawn();
        return new Location(spawn.getX(), spawn.getY(), spawn.getZ());
    }

    private void dies(Npc npc) {
        WorldLoopExtension.runInPass(() -> workshop.onKill(npc, player, false));
    }

    @Nested
    class OnKill {
        @ParameterizedTest
        @EnumSource(Room.class)
        void onKill_shouldBringTheServantIntoTheRoomOfTheWardens(Room room) {
            lastWardenDies(room);

            assertThat(spawned).singleElement().satisfies(servant -> {
                assertThat(servant.getId()).isEqualTo(room.floor() == 0 ? 22_405 : 22_408);
                assertThat(placeOf(servant)).isEqualTo(room.servant);
            });
        }

        @ParameterizedTest
        @EnumSource(Room.class)
        void onKill_shouldBringTheNextServant_onceTheLastOneHasDied(Room room) {
            lastWardenDies(room);
            dies(spawned.getLast());

            lastWardenDies(room);

            assertThat(spawned)
                    .hasSize(2)
                    .extracting(TullyWorkshopTest::placeOf)
                    .containsOnly(room.servant);
        }

        @ParameterizedTest
        @EnumSource(Room.class)
        void onKill_shouldBringTheAgentIntoTheRoomOfTheThirdServant(Room room) {
            ReflectionTestUtils.setField(workshop, "nextServantIdx", 2);
            lastWardenDies(room);

            dies(spawned.getLast());

            assertThat(spawned.getLast().getId()).isEqualTo(AGENT);
            assertThat(placeOf(spawned.getLast())).isEqualTo(room.agent);
        }

        private void lastWardenDies(Room room) {
            deathCount[room.floor()][room.ordinal() % 4] = room.floor() == 0 ? 6 : 9;
            dies(npc(WARDEN, room.agent));
        }
    }

    @Nested
    class OnFirstTalk {
        @Test
        void onFirstTalk_shouldShowTheWay_whenTheServerHasStartedWithADeadTully() {
            when(raidBosses.getRaidBossStatusId(TULLY)).thenReturn(RaidBossStatus.DEAD);
            WorldLoopExtension.runInPass(workshop::onActivate);

            assertThat(talkTo(ghostAt(GHOST_OF_TULLY))).isEqualTo("32370-01.htm");
        }

        @Test
        void onFirstTalk_shouldKnowTheGhostsApart_whenTullyHasDied() {
            final Npc tully = mock(Npc.class);
            when(tully.getId()).thenReturn(TULLY);
            when(tully.isInsideRadius2D(anyInt(), anyInt(), anyInt(), anyInt())).thenReturn(true);
            dies(tully);
            final Npc hiding = ghostAt(GHOST_THAT_HIDES);

            assertThat(talkTo(ghostAt(GHOST_OF_TULLY))).isEqualTo("32370-01.htm");
            assertThat(talkTo(hiding)).isNull();
            verify(hiding).deleteMe();
        }

        @Test
        void onFirstTalk_shouldGiveTheThanksOfThePillar() {
            dies(npc(PILLAR, new Location(21_008, 244_000, 11_087)));

            assertThat(talkTo(spawned.getLast())).isEqualTo("32370-02.htm");
        }

        private Npc ghostAt(Location place) {
            return spawned.stream()
                    .filter(npc -> (npc.getId() == GHOST) && placeOf(npc).equals(place))
                    .findFirst()
                    .orElseThrow();
        }

        private String talkTo(Npc npc) {
            return WorldLoopExtension.callInPass(() -> workshop.onFirstTalk(npc, player));
        }
    }

    @Nested
    class OnAttack {
        @Test
        void onAttack_shouldEndTheHateAlone_whenTheAttackerStandsOnAnotherLevel() {
            final Monster zelos = monster(ZELOS);
            when(player.getZ()).thenReturn(200);

            isHit(zelos);

            verify(player).teleToLocation(50, -50, 0);
            verifyTheWoundsAreRemembered(zelos);
        }

        @Test
        void onAttack_shouldEndTheHateAlone_whenKiretcenahHealsAnotherChallenger() {
            final Monster kiretcenah = monster(25_602);
            final Monster temenir = monster(TEMENIR);
            ReflectionTestUtils.setField(workshop, "spawnedFollowers", List.of(kiretcenah, temenir, monster(25_601)));
            quests.when(() -> Quest.getRandom(1_000)).thenReturn(999);

            isHit(temenir);

            verify(kiretcenah).setTarget(temenir);
            verifyTheWoundsAreRemembered(kiretcenah);
        }

        private Monster monster(int id) {
            final Monster monster = mock(Monster.class);
            when(monster.getId()).thenReturn(id);
            when(monster.asMonster()).thenReturn(monster);
            when(monster.getAI()).thenReturn(mock(CreatureAI.class));
            return monster;
        }

        private void isHit(Monster monster) {
            WorldLoopExtension.runInPass(() -> workshop.onAttack(monster, player, 1, false, null));
        }

        private static void verifyTheWoundsAreRemembered(Monster monster) {
            verify(monster).stopHatingEverybody();
            verify(monster, never()).clearAggroList();
        }
    }
}
