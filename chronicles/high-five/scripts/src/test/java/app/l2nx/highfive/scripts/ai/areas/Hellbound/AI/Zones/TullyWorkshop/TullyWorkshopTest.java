/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TullyWorkshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TullyWorkshopTest {
    // A loop per test: servants, doors and the seventh floor leave their timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int WARDEN = 22_423;
    private static final int OTHER_WARDEN = 22_431;
    private static final int AGENT = 32_372;
    private static final int CUBIC = 32_467;
    private static final int DORIAN = 32_373;
    private static final int DARION = 25_603;
    private static final int TEMENIR = 25_600;
    private static final int DRAXIUS = 25_601;
    private static final int KIRETCENAH = 25_602;
    private static final int SERVITOR = 25_596;
    private static final Location SIXTH_FLOOR = new Location(-12_176, 279_696, -13_596);
    private static final Location SEVENTH_FLOOR = new Location(-12_501, 281_397, -11_936);
    private static final Location EIGHTH_FLOOR = new Location(-12_176, 279_696, -10_492);
    private static final Location ROOF = new Location(21_935, 243_923, 11_088);
    private static final Location PLACE_OF_THE_AGENT = new Location(-12_527, 279_714, -11_622, 16_384);
    private static final SkillHolder BLESSING = new SkillHolder(5526, 1);

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Speech speech = mock(Speech.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final RaidBossSpawnManager raidBosses = mock(RaidBossSpawnManager.class);
    private final Map<Npc, Location> standing = new LinkedHashMap<>();
    private final Map<Integer, Npc> byHandle = new HashMap<>();
    private final Map<Integer, Door> doors = new HashMap<>();
    private final Map<Integer, Boolean> open = new TreeMap<>();
    private final Deque<Integer> rolls = new ArrayDeque<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    /** How many wardens have fallen in each room when it begins, by the limit of its floor. */
    private final Map<Integer, Integer> wardensAtFirst = new HashMap<>(Map.of(7, 6, 10, 9));

    private MockedStatic<Health> health;
    private int nextHandle = 1_000;
    private ScriptPlay play;
    private Player player;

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

        private int firstServant() {
            return ordinal() < 4 ? 22_405 : 22_408;
        }

        private boolean holds(ILocational place) {
            return isAt(place, agent) || ((this != FLOOR_8_ROOM_3) && isAt(place, servant));
        }
    }

    private static boolean isAt(ILocational place, Location other) {
        return (place.getX() == other.getX()) && (place.getY() == other.getY()) && (place.getZ() == other.getZ());
    }

    private final class Dice implements RandomGenerator {
        @Override
        public long nextLong() {
            throw new AssertionError("a draw the test does not know");
        }

        @Override
        public int nextInt(int bound) {
            if (wardensAtFirst.containsKey(bound)) {
                return wardensAtFirst.get(bound);
            }
            final int roll = rolls.remove();
            assertThat(roll).isLessThan(bound);
            return roll;
        }
    }

    @BeforeEach
    void setUp() {
        bind(FixedClockBinding.bind(WorldLoopExtension.callInPass(ClockBridge::clock), Dice::new));
        bind(mockStatic(World.class))
                .when(() -> World.findObject(anyInt()))
                .thenAnswer(call -> byHandle.get(call.<Integer>getArgument(0)));
        final MockedStatic<Doors> doorMoves = bind(mockStatic(Doors.class));
        doorMoves
                .when(() -> Doors.get(anyInt()))
                .thenAnswer(call -> doors.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
        doorMoves.when(() -> Doors.open(any())).thenAnswer(call -> open.put(numberOf(call.getArgument(0)), true));
        doorMoves.when(() -> Doors.close(any())).thenAnswer(call -> open.put(numberOf(call.getArgument(0)), false));
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt())).thenAnswer(call -> zone(call.getArgument(0)));
        bind(mockStatic(ZoneManager.class)).when(ZoneManager::getInstance).thenReturn(zones);
        when(raidBosses.getRaidBossStatusId(DARION)).thenReturn(RaidBossStatus.ALIVE);
        bind(mockStatic(RaidBossSpawnManager.class))
                .when(RaidBossSpawnManager::getInstance)
                .thenReturn(raidBosses);
        health = bind(mockStatic(Health.class));
        bind(mockStatic(Parting.class))
                .when(() -> Parting.sendAway(any(), any(), any()))
                .thenAnswer(call -> {
                    final Iterable<Player> players = call.getArgument(0);
                    final Predicate<Player> stillDue = call.getArgument(1);
                    final Consumer<Player> piece = call.getArgument(2);
                    players.forEach(one -> {
                        if (stillDue.test(one)) {
                            piece.accept(one);
                        }
                    });
                    return null;
                });

        play = bind(new ScriptPlay(new TullyWorkshop(
                ScriptPlay.timers(), spawns, movements, ai, casting, death, speech, neighbours, new Parties())));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Npc npc = npc(call.getArgument(0), call.getArgument(1));
            standing.put(npc, call.getArgument(1));
            return npc;
        });
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    standing.remove(npc);
                    byHandle.remove(npc.getObjectId());
                    Lives.end(npc);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        player = player(0);
    }

    private <T extends AutoCloseable> T bind(T binding) {
        bindings.add(binding);
        return binding;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private int numberOf(Door door) {
        return doors.entrySet().stream()
                .filter(known -> known.getValue() == door)
                .findFirst()
                .orElseThrow()
                .getKey();
    }

    private static ZoneType zone(int id) {
        final ZoneType zone = mock(ZoneType.class);
        when(zone.isInsideZone(any(ILocational.class)))
                .thenAnswer(call -> Arrays.stream(Room.values())
                        .anyMatch(room -> (room.zoneId == id) && room.holds(call.getArgument(0))));
        return zone;
    }

    /** Stands so far from every NPC of these tests. */
    private Player player(int away) {
        final Player one = play.player();
        when(one.getPlayerClass()).thenReturn(PlayerClass.DUELIST);
        when(one.getX()).thenReturn(away);
        when(one.isInsideRadius3D(any(ILocational.class), anyInt())).thenReturn(true);
        return one;
    }

    private static Party party(Player leader, Player... others) {
        final List<Player> members = new ArrayList<>(List.of(leader));
        members.addAll(List.of(others));
        final Party party = mock(Party.class);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getMembers()).thenReturn(members);
        members.forEach(member -> when(member.getParty()).thenReturn(party));
        return party;
    }

    /** Distances are measured from the middle of the world: where the NPC stands only its spawn tells. */
    private <T extends Attackable> T furnish(T npc, Location place) {
        final int handle = nextHandle++;
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getLocation()).thenReturn(place);
        when(npc.isInsideRadius3D(any(ILocational.class), anyInt()))
                .thenAnswer(call -> isAt(call.getArgument(0), place));
        final Spawn spawn = mock(Spawn.class);
        when(spawn.getX()).thenReturn(place.getX());
        when(spawn.getY()).thenReturn(place.getY());
        when(spawn.getZ()).thenReturn(place.getZ());
        when(npc.getSpawn()).thenReturn(spawn);
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn(1_000.0);
        byHandle.put(handle, npc);
        return npc;
    }

    private Attackable npc(int npcId, Location place) {
        if ((npcId < TEMENIR) || (npcId > KIRETCENAH)) {
            return furnish(play.npc(npcId), place);
        }
        final Monster challenger = mock(Monster.class);
        when(challenger.getId()).thenReturn(npcId);
        final var template = play.npc(npcId).getTemplate();
        when(challenger.getTemplate()).thenReturn(template);
        when(challenger.hasMinions()).thenReturn(true);
        return furnish(challenger, place);
    }

    private List<Attackable> all(int... npcIds) {
        return standing.keySet().stream()
                .filter(npc -> Arrays.stream(npcIds).anyMatch(id -> id == npc.getId()))
                .map(Attackable.class::cast)
                .toList();
    }

    private Attackable theOnly(int npcId) {
        final List<Attackable> found = all(npcId);
        assertThat(found).as("the NPCs " + npcId).hasSize(1);
        return found.getFirst();
    }

    private void kill(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.kill(player, npc);
        standing.remove(npc);
    }

    private void finishCast(Npc npc, int skillId, Player target) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);
        final OnNpcSkillFinished finished = OnNpcSkillFinished.builder()
                .caster(npc)
                .skill(skill)
                .target(target)
                .build();
        WorldLoopExtension.runInPass(() -> npc.getTemplate()
                .getListeners(EventType.ON_NPC_SKILL_FINISHED)
                .forEach(listener -> listener.executeEvent(finished)));
    }

    private void roll(Integer... next) {
        rolls.clear();
        rolls.addAll(List.of(next));
    }

    @Nested
    class Ways {
        @Test
        void dorian_shouldLeadAWholePartyIn() {
            final Player member = player(301);
            final Npc dorian = npc(DORIAN, new Location(1, 2, 3));
            play.click(player, dorian, "enter");
            party(player, member);
            play.click(member, dorian, "enter");
            play.click(player, dorian, "enter");

            assertThat(play.pagesOf(player)).containsExactly("32373-02a.htm", "32373-02.htm");
            assertThat(play.pagesOf(member)).containsExactly("32373-02a.htm");
            verifyNoInteractions(movements);

            when(member.getX()).thenReturn(300);
            play.click(player, dorian, "enter");
            verify(movements).teleportNear(player, new Location(-13_400, 272_827, -15_300));
            verify(movements).teleportNear(member, new Location(-13_400, 272_827, -15_300));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"WARSMITH, doorman-01.htm", "MAESTRO, doorman-01c.htm"})
        void gatekeeper_shouldKnowAMaestro(PlayerClass playerClass, String page) {
            when(player.getPlayerClass()).thenReturn(playerClass);

            play.firstTalk(player, npc(18_461, new Location(1, 2, 3)));

            assertThat(play.pagesOf(player)).containsExactly(page);
        }

        @ParameterizedTest(name = "{0} at x {1}: {2}")
        @CsvSource({
            "18445, 0, 19260001 19260002",
            "18446, 0, 19260003",
            "18447, 0, 19260003 19260004 19260005",
            "18448, 0, 19260006 19260007",
            "18449, 0, 19260007 19260008",
            "18450, 0, 19260010",
            "18451, 0, 19260011 19260012",
            "18452, 0, 19260009 19260011",
            "18453, 0, 19260013 19260014 19260023",
            "18454, 0, 19260015 19260023",
            "18455, 0, 19260016",
            "18455, -14610, 19260019",
            "18456, 0, 19260017 19260018",
            "18457, 0, 19260020 19260021",
            "18458, 0, 19260022",
            "18459, 0, 19260018",
            "18460, 0, 19260051",
            "18461, 0, 19260052"
        })
        void gatekeeper_shouldOpenItsDoors_andLeaveTheShuttingToThem(int npcId, int x, String numbers) {
            final Npc gatekeeper = npc(npcId, new Location(1, 2, 3));
            when(gatekeeper.getX()).thenReturn(x);

            play.click(player, gatekeeper, "open");
            play.pass(Duration.ofSeconds(110));
            play.click(player, gatekeeper, "open");
            play.pass(Duration.ofSeconds(119));

            assertThat(open)
                    .isEqualTo(
                            Arrays.stream(numbers.split(" ")).collect(Collectors.toMap(Integer::valueOf, _ -> true)));
        }

        /** {@code DoorsTest} knows that they count from the last time they were opened. */
        @Test
        void doors_shouldShutTwoMinutesAfterTheyWereOpened() throws IOException {
            try (Stream<String> lines = Files.lines(Path.of("data/Doors.xml"))) {
                assertThat(lines.filter(line -> line.contains("name=\"tolles_door_")))
                        .hasSize(27)
                        .allMatch(line -> line.contains(" close_time=\"120\""));
            }
        }

        @ParameterizedTest(name = "{0} {1}")
        @CsvSource({
            "32753, up, -12700, 273340, -13600",
            "32754, up, -13246, 275740, -11936",
            "32754, down, -12894, 273900, -15296",
            "32755, up, -12798, 273458, -10496",
            "32755, down, -12718, 273490, -13600",
            "32756, up, -13500, 275912, -9032",
            "32756, down, -13246, 275740, -11936"
        })
        void device_shouldTakeWhoIsNear(int npcId, String link, int x, int y, int z) {
            final Player near = player(4_000);
            final Player far = player(4_001);
            party(player, near, far);

            play.click(player, npc(npcId, new Location(1, 2, 3)), link);

            final Location place = new Location(x, y, z);
            verify(movements).teleportNear(player, place);
            verify(movements).teleportNear(near, place);
            verifyNoMoreInteractions(movements);
        }

        @Test
        void device_shouldRefuse_inThisOrder() {
            final Npc device = npc(32_754, new Location(1, 2, 3));
            when(player.getX()).thenReturn(4_001);

            play.click(player, device, "up");
            verify(player).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            final Player member = player(4_001);
            party(player, member);
            play.click(member, device, "down");
            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            play.click(player, device, "up");
            verify(player).tell(MessageKey.YOU_ARE_TOO_FAR_FROM_THE_NPC_FOR_THAT_TO_WORK);

            verifyNoInteractions(movements);
        }

        @Test
        void cubic_shouldShowItsPage_byItsFloor() {
            play.firstTalk(player, npc(CUBIC, new Location(-12_752, 279_696, -13_596)));
            play.firstTalk(player, npc(CUBIC, new Location(-12_752, 279_696, -10_492)));
            play.firstTalk(player, npc(CUBIC, PLACE_OF_THE_AGENT));

            assertThat(play.pagesOf(player)).containsExactly("32467-01.htm", "32467-02.htm", "32467-03.htm");
        }

        @ParameterizedTest(name = "way {0}")
        @ValueSource(ints = {0, 1, 2})
        void cubic_shouldLeadToItsFloor(int way) {
            final Location place = List.of(SIXTH_FLOOR, EIGHTH_FLOOR, ROOF).get(way);
            final Npc cubic = npc(CUBIC, new Location(1, 2, 3));
            final String link = "cube68_tp_" + way;
            play.click(player, cubic, link);
            verify(movements).teleport(player, place);

            final Player near = player(6_000);
            party(player, near, player(6_001));
            play.click(near, cubic, link);
            verify(near).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            when(player.getX()).thenReturn(3_001);
            play.click(player, cubic, link);
            assertThat(play.pagesOf(player)).containsExactly("32467-04.htm");
            when(player.getX()).thenReturn(3_000);
            play.click(player, cubic, link);

            verify(movements).teleportNear(player, place);
            verify(movements).teleportNear(near, place);
            verifyNoMoreInteractions(movements);
        }

        @ParameterizedTest(name = "{0}, {1} higher: {2}")
        @CsvSource({"22377, 151, true", "22378, -151, true", "22379, 150, false", "22383, -150, false"})
        void monster_shouldFetchWhoStandsOnAnotherLevel(int npcId, int higher, boolean fetches) {
            final Attackable monster = npc(npcId, new Location(1, 2, 3));
            when(monster.getX()).thenReturn(1_000);
            when(monster.getY()).thenReturn(2_000);
            when(monster.getZ()).thenReturn(300);
            when(player.getZ()).thenReturn(300 + higher);

            play.attack(player, monster, false);

            verify(movements, times(fetches ? 1 : 0)).teleport(player, new Location(1_050, 1_950, 300));
            // One that turns away from its enemies still knows who has wounded it.
            verify(ai, times(fetches ? 1 : 0)).forgetHate(monster);
            verifyNoMoreInteractions(ai);
        }
    }

    @Nested
    class Rooms {
        private void wardenFalls(Room room) {
            kill(npc(WARDEN, room.agent));
        }

        private Attackable servantOf(Room room) {
            wardenFalls(room);
            return theOnly(room.firstServant());
        }

        @ParameterizedTest
        @EnumSource(Room.class)
        void room_shouldCallAServant_whenEnoughWardensHaveFallen(Room room) {
            wardensAtFirst.put(7, 5);
            wardensAtFirst.put(10, 8);
            wardenFalls(room);
            assertThat(standing).isEmpty();

            kill(npc(OTHER_WARDEN, room.agent));

            assertThat(standing).containsExactly(Map.entry(theOnly(room.firstServant()), room.servant));
        }

        @Test
        void warden_shouldCountForNothing_outsideOfTheRooms() {
            kill(npc(WARDEN, new Location(1, 2, 3)));

            assertThat(standing).isEmpty();
        }

        @ParameterizedTest
        @EnumSource(Room.class)
        void nextServant_shouldCome_onceTheLastOneHasDied(Room room) {
            final Attackable first = servantOf(room);
            wardenFalls(Room.values()[(room.ordinal() + 1) % 8]);
            assertThat(standing).hasSize(1);
            // The others count on, and the turn stays.
            roll(2, 2, 2, 500);
            kill(first);

            wardenFalls(room);

            assertThat(standing).hasSize(1);
            assertThat(theOnly(room.firstServant())).isNotSameAs(first);
        }

        /** The room of the slain servant begins at 0, every other one is one more times what is rolled. */
        @ParameterizedTest(name = "rolls {0} {1} {2}: {3}")
        @CsvSource({
            "1, 2, 0, FLOOR_6_ROOM_3",
            "1, 1, 1, FLOOR_6_ROOM_2",
            "0, 1, 2, FLOOR_6_ROOM_4",
            "0, 0, 1, FLOOR_6_ROOM_4",
            "0, 0, 0,"
        })
        void fullestRoom_shouldCallTheNextServant(int second, int third, int fourth, Room calls) {
            final Attackable servant = servantOf(Room.FLOOR_6_ROOM_1);
            roll(second, third, fourth, 0);
            kill(servant);

            wardenFalls(Room.FLOOR_6_ROOM_1);

            assertThat(List.copyOf(standing.values())).isEqualTo(calls == null ? List.of() : List.of(calls.servant));
        }

        @ParameterizedTest(name = "a roll of {0}: {1}")
        @CsvSource({"500, 22408", "501, 22409"})
        void floors_shouldShareTheTurnOfTheServants(int roll, int next) {
            final Attackable servant = servantOf(Room.FLOOR_6_ROOM_1);
            roll(0, 0, 0, roll);
            kill(servant);

            wardenFalls(Room.FLOOR_8_ROOM_1);

            theOnly(next);
        }

        /** The third one in turn stands in its room then. */
        private Attackable thirdServantOf(Room room) {
            for (int turn = 0; turn < 2; turn++) {
                fillUntilAServantComes(room);
                roll(0, 0, 0, 501);
                kill(theOnly(room.firstServant() + turn));
            }
            fillUntilAServantComes(room);
            return theOnly(room.firstServant() + 2);
        }

        private void fillUntilAServantComes(Room room) {
            for (int warden = 0; (warden < 10) && standing.isEmpty(); warden++) {
                wardenFalls(room);
            }
        }

        @ParameterizedTest
        @EnumSource(Room.class)
        void thirdServant_shouldBringTheAgent_intoTheRoomThatHasCalledIt(Room room) {
            kill(thirdServantOf(room));

            assertThat(standing).containsExactly(Map.entry(theOnly(AGENT), room.agent));
            wardenFalls(room);
            assertThat(standing).hasSize(1);

            play.pass(Duration.ofMinutes(3).minusMillis(1));
            theOnly(AGENT);
            play.pass(Duration.ofMillis(1));
            assertThat(standing).isEmpty();
            // Its floor was counted anew, and the turn begins again.
            wardenFalls(room);
            theOnly(room.firstServant());
        }

        @ParameterizedTest
        @EnumSource(value = RaidBossStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "ALIVE")
        void thirdServant_shouldBringNobody_whenDarionIsNotThere(RaidBossStatus status) {
            when(raidBosses.getRaidBossStatusId(DARION)).thenReturn(status);
            final Attackable third = thirdServantOf(Room.FLOOR_6_ROOM_2);

            kill(third);

            assertThat(standing).isEmpty();
            wardenFalls(Room.FLOOR_6_ROOM_2);
            theOnly(22_405);
        }

        @Test
        void agent_shouldGoAtOnce_whenItIsSentAway() {
            kill(thirdServantOf(Room.FLOOR_6_ROOM_2));

            play.click(player, theOnly(AGENT), "despawn_agent");

            assertThat(standing).isEmpty();
            wardenFalls(Room.FLOOR_6_ROOM_2);
            theOnly(22_405);
        }

        @Test
        void servant_shouldLeaveAfterThreeMinutes_onceNobodyTouchesIt() {
            final Attackable servant = servantOf(Room.FLOOR_6_ROOM_1);
            when(ai.intentionOf(servant)).thenReturn(Intention.ATTACK);
            play.pass(Duration.ofMinutes(3));
            when(ai.intentionOf(servant)).thenReturn(Intention.CAST);
            play.pass(Duration.ofMinutes(3));
            when(ai.intentionOf(servant)).thenReturn(Intention.ACTIVE);
            when(servant.getCurrentHp()).thenReturn(999.0);
            play.pass(Duration.ofMinutes(3));
            when(servant.getCurrentHp()).thenReturn(1_000.0);
            play.pass(Duration.ofMinutes(3).minusMillis(1));
            assertThat(standing).containsOnlyKeys(servant);

            play.pass(Duration.ofMillis(1));

            assertThat(standing).isEmpty();
            wardenFalls(Room.FLOOR_6_ROOM_1);
            theOnly(22_405);
        }

        @ParameterizedTest(name = "{0} fails: {1}")
        @CsvSource({"22405, false", "22406, false", "22407, true", "22408, false", "22409, false", "22410, true"})
        void servant_shouldShout_whenItDies(int npcId, boolean fails) {
            when(player.getName()).thenReturn("Hunter");
            final Attackable servant = npc(npcId, new Location(1, 2, 3));

            kill(servant);

            if (fails) {
                verify(speech).shout(servant, NpcStringId.I_FAILED_PLEASE_FORGIVE_ME_DARION);
            } else {
                verify(speech).shout(servant, NpcStringId.S1_I_LL_BE_BACK_DON_T_GET_COMFORTABLE, "Hunter");
            }
            verifyNoMoreInteractions(speech);
        }

        @ParameterizedTest(name = "the servant {0}: {1} HP")
        @CsvSource({"22405, 1001, 109", "22406, 500, 108", "22407, 333, 107", "22410, 166, 104"})
        void servant_shouldDrainItsPartOfALife(int npcId, int wound, int itsHp) {
            final Attackable servant = npc(npcId, new Location(1, 2, 3));
            when(servant.getCurrentHp()).thenReturn(100.0);
            when(player.getName()).thenReturn("Hunter");
            when(player.getCurrentHp()).thenReturn(1_001.0);

            finishCast(servant, 5391, player);
            verifyNoInteractions(death, speech);
            finishCast(servant, 5392, player);

            verify(death).wound(player, wound, null);
            verify(speech).say(servant, NpcStringId.S1_THANK_YOU_FOR_GIVING_ME_YOUR_LIFE, "Hunter");
            health.verify(() -> Health.setHp(servant, itsHp));
        }

        @Test
        void agent_shouldTalkToTheLeaderOfAPartyOnly() {
            final Npc agent = npc(AGENT, Room.FLOOR_8_ROOM_2.agent);
            play.firstTalk(player, agent);
            final Player member = player(0);
            party(player, member);
            play.firstTalk(member, agent);
            play.firstTalk(player, agent);
            play.firstTalk(player, npc(AGENT, PLACE_OF_THE_AGENT));

            assertThat(play.pagesOf(member)).containsExactly("32372-01a.htm");
            assertThat(play.pagesOf(player)).containsExactly("32372-01a.htm", "32372-01.htm", "32372-02.htm");
        }

        @Test
        void agent_shouldLeadToTheSeventhFloor_whereAnotherOneWaits() {
            kill(thirdServantOf(Room.FLOOR_6_ROOM_1));
            final Npc agent = theOnly(AGENT);

            play.click(player, agent, "tele_to_7th_floor");
            verify(movements).teleport(player, SEVENTH_FLOOR);
            assertThat(standing.values()).containsExactly(Room.FLOOR_6_ROOM_1.agent, PLACE_OF_THE_AGENT);

            final Player near = player(6_000);
            party(player, near, player(6_001));
            play.click(near, agent, "tele_to_7th_floor");
            verify(near).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            play.click(player, agent, "tele_to_7th_floor");

            verify(movements).teleportNear(player, SEVENTH_FLOOR);
            verify(movements).teleportNear(near, SEVENTH_FLOOR);
            verifyNoMoreInteractions(movements);
            assertThat(all(AGENT)).hasSize(2);
        }

        @Test
        void agent_shouldLeadNobody_whenNoneHasComeToARoom() {
            play.click(player, npc(AGENT, PLACE_OF_THE_AGENT), "tele_to_7th_floor");

            verifyNoInteractions(movements);
            assertThat(standing).isEmpty();
        }
    }

    @Nested
    class SeventhFloor {
        private Npc agent;

        /** The floor is full, and an agent waits there. */
        @BeforeEach
        void setUp() {
            play.start();
            final Rooms rooms = new Rooms();
            final Map<Npc, Location> floor = new LinkedHashMap<>(standing);
            standing.clear();
            kill(rooms.thirdServantOf(Room.FLOOR_6_ROOM_1));
            final Npc below = theOnly(AGENT);
            play.click(player, below, "tele_to_7th_floor");
            agent = all(AGENT).getLast();
            standing.remove(below);
            standing.putAll(floor);
            clearInvocations(movements, speech);
        }

        private void assertFloorIsFull() {
            final Map<Integer, Long> kinds = standing.keySet().stream()
                    .filter(npc -> npc != agent)
                    .collect(Collectors.groupingBy(npc -> npc.getId(), Collectors.counting()));
            assertThat(kinds)
                    .isEqualTo(Map.of(25_597, 16L, 25_598, 8L, 25_599, 8L, TEMENIR, 1L, DRAXIUS, 1L, KIRETCENAH, 1L));
        }

        private List<Attackable> challengers() {
            return all(TEMENIR, DRAXIUS, KIRETCENAH);
        }

        @Test
        void floor_shouldBeFullFromTheStart() {
            assertFloorIsFull();
            assertThat(standing)
                    .containsEntry(theOnly(KIRETCENAH), new Location(-12_528, 279_488, -11_622, 16_384))
                    .containsEntry(theOnly(TEMENIR), new Location(-12_736, 279_681, -11_622, 0))
                    .containsEntry(theOnly(DRAXIUS), new Location(-12_324, 279_681, -11_622, 32_768))
                    .containsValue(new Location(-12_281, 281_497, -11_935, 49_151))
                    .containsValue(new Location(-11_599, 281_323, -11_933, -23_808))
                    .containsValue(new Location(-14_281, 280_229, -11_936, 0));
        }

        @Test
        void blessing_shouldTakeThePartyUp() {
            final Player member = player(401);
            party(player, member);
            play.click(player, agent, "buff");
            assertThat(play.pagesOf(player)).containsExactly("32372-01b.htm");
            verifyNoInteractions(casting);

            when(member.getX()).thenReturn(400);
            play.click(player, agent, "buff");
            verify(casting).cast(agent, player, BLESSING);
            verify(casting).cast(agent, member, BLESSING);
            finishCast(agent, 5526, member);
            finishCast(agent, 5527, player);
            verify(movements).teleportNear(member, ROOF);
            verifyNoMoreInteractions(movements);
        }

        @Test
        void agent_shouldGoAMinuteAfterTheBlessing_withWhomeverStandsThere() {
            final Player late = player(0);
            final Player gone = player(0);
            party(player);
            doAnswer(call -> {
                        List.of(late, gone).forEach(call.getArgument(3));
                        return null;
                    })
                    .when(neighbours)
                    .forEach(eq(agent), eq(300), eq(Player.class), any());
            when(gone.isInsideRadius3D(PLACE_OF_THE_AGENT, 300)).thenReturn(false);

            play.click(player, agent, "buff");
            play.pass(Duration.ofSeconds(30));
            play.click(player, agent, "buff");
            play.pass(Duration.ofSeconds(30).minusMillis(1));
            assertThat(standing).containsKey(agent);
            play.pass(Duration.ofMillis(1));

            assertThat(standing).doesNotContainKey(agent);
            verify(movements).teleportNear(late, EIGHTH_FLOOR);
            verifyNoMoreInteractions(movements);
            assertThat(challengers()).hasSize(3);
        }

        @Test
        void agent_shouldBlessAPartyOnly_atTheWordOfItsLeader() {
            play.click(player, agent, "buff");
            final Player member = player(0);
            party(player, member);
            play.click(member, agent, "buff");

            assertThat(play.pagesOf(player)).containsExactly("32372-01a.htm");
            assertThat(play.pagesOf(member)).containsExactly("32372-01a.htm");
            verifyNoInteractions(casting);
        }

        @Test
        void refusal_shouldBringTheChallengersUponTheParty() {
            final Player victim = player(0);
            final Party party = party(player, victim);
            final Player dead = player(0);
            when(dead.isDead()).thenReturn(true);
            when(party.getRandomPlayer()).thenReturn(victim, dead, player);
            when(((Monster) theOnly(TEMENIR)).hasMinions()).thenReturn(false);

            play.click(player, agent, "refuse");

            assertThat(standing).doesNotContainKey(agent);
            verify(ai).attack(theOnly(KIRETCENAH), victim, 999);
            verify(ai).attack(theOnly(DRAXIUS), player, 999);
            verifyNoMoreInteractions(ai);
            verify(spawns, times(2)).spawnMinion(theOnly(TEMENIR), SERVITOR);
            verify(spawns, times(2)).spawnMinion(any(), anyInt());
        }

        @Test
        void whoIsAlone_shouldBeAttackedByAll_afterARefusal() {
            kill(theOnly(DRAXIUS));

            play.click(player, agent, "refuse");

            verify(ai).attack(theOnly(KIRETCENAH), player, 999);
            verify(ai).attack(theOnly(TEMENIR), player, 999);
            verifyNoMoreInteractions(ai);
        }

        @Test
        void fight_shouldBegin_whenAChallengerIsCalledForHelp() {
            final Attackable temenir = theOnly(TEMENIR);
            when(((Monster) temenir).hasMinions()).thenReturn(false);

            play.callForHelp(temenir, theOnly(DRAXIUS), player);

            assertThat(standing).doesNotContainKey(agent);
            verify(spawns, times(2)).spawnMinion(temenir, SERVITOR);
            verifyNoInteractions(ai);
        }

        /** Also when more calls for help and a refusal follow. */
        @Test
        void floor_shouldBeOver_twentyMinutesAfterTheFightHasBegun() {
            play.callForHelp(theOnly(TEMENIR), theOnly(DRAXIUS), player);
            play.pass(Duration.ofMinutes(10));
            play.callForHelp(theOnly(TEMENIR), theOnly(DRAXIUS), player);
            play.pass(Duration.ofMinutes(10).minusMillis(1));
            assertFloorIsFull();

            try (BusyMassWork work = new BusyMassWork()) {
                play.pass(Duration.ofMillis(1));
                assertFloorIsFull();
                work.end();
            }

            assertThat(standing).isEmpty();
        }

        @Test
        void floor_shouldBeOver_whenTheThirdChallengerFalls_andBeginAnew() {
            final Player late = player(0);
            doAnswer(call -> {
                        call.<Consumer<Player>>getArgument(3).accept(late);
                        return null;
                    })
                    .when(neighbours)
                    .forEach(any(), eq(500), eq(Player.class), any());
            play.callForHelp(theOnly(TEMENIR), theOnly(DRAXIUS), player);
            // One of somebody else.
            kill(npc(TEMENIR, PLACE_OF_THE_AGENT));
            kill(theOnly(KIRETCENAH));
            kill(theOnly(TEMENIR));
            assertThat(standing).hasSize(33);

            kill(theOnly(DRAXIUS));
            assertThat(standing).isEmpty();
            play.pass(Duration.ofMinutes(1).minusMillis(1));
            assertThat(standing).isEmpty();
            play.pass(Duration.ofMillis(1));
            assertThat(standing).containsExactly(Map.entry(theOnly(CUBIC), PLACE_OF_THE_AGENT));

            play.pass(Duration.ofMinutes(10).minusMillis(1));
            verify(movements, never()).teleportNear(any(), any());
            play.pass(Duration.ofMillis(1));
            verify(movements).teleportNear(late, EIGHTH_FLOOR);
            assertThat(standing).isEmpty();
            play.pass(Duration.ofMinutes(2).minusMillis(1));
            assertThat(standing).isEmpty();
            play.pass(Duration.ofMillis(1));
            assertFloorIsFull();

            // The end of the first fight is of no account for the second one.
            play.pass(Duration.ofMinutes(20));
            assertFloorIsFull();
            challengers().forEach(TullyWorkshopTest.this::kill);
            assertThat(standing).isEmpty();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {TEMENIR, KIRETCENAH})
        void draxius_shouldGiveSomeOfHisHealth_toWhomeverIsStruck(int friendId) {
            final Attackable friend = theOnly(friendId);
            final Attackable draxius = theOnly(DRAXIUS);

            play.attack(player, friend, false);

            health.verify(() -> Health.giveHp(draxius, -0.1));
            health.verify(() -> Health.giveHp(friend, 0.1));
            health.verifyNoMoreInteractions();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {TEMENIR, DRAXIUS})
        void kiretcenah_shouldHealWhomeverIsStruck_onceHisHandsAreFree(int friendId) {
            final Attackable friend = theOnly(friendId);
            final Attackable kiretcenah = theOnly(KIRETCENAH);
            when(kiretcenah.isInsideRadius3D(friend, 1_100)).thenReturn(true);
            when(kiretcenah.isCastingNow()).thenReturn(true);
            play.attack(player, friend, false);
            verifyNoInteractions(casting);

            when(kiretcenah.isCastingNow()).thenReturn(false);
            play.attack(player, friend, false);

            verify(casting).cast(kiretcenah, friend, new SkillHolder(4065, 11));
            verifyNoMoreInteractions(casting);
        }

        /** Out of reach the heal breaks off, and he would stand there instead of fighting. */
        @Test
        void kiretcenah_shouldFightOn_whenTheStruckOneIsOutOfReach() {
            when(theOnly(KIRETCENAH).isInsideRadius3D(theOnly(TEMENIR), 1_100)).thenReturn(false);

            play.attack(player, theOnly(TEMENIR), false);

            verifyNoInteractions(casting);
        }

        @Test
        void draxius_shouldKeepHisLastHealth() {
            when(theOnly(DRAXIUS).getCurrentHp()).thenReturn(1.0);

            play.attack(player, theOnly(TEMENIR), false);

            health.verifyNoInteractions();
        }

        @Test
        void challengers_shouldHelpNobody_onceTheyOrTheStruckOneHaveFallen() {
            final Attackable temenir = theOnly(TEMENIR);
            when(temenir.isDead()).thenReturn(true);
            play.attack(player, temenir, false);
            when(temenir.isDead()).thenReturn(false);
            kill(theOnly(DRAXIUS));
            kill(theOnly(KIRETCENAH));
            play.attack(player, temenir, false);
            // One of somebody else.
            play.attack(player, npc(TEMENIR, PLACE_OF_THE_AGENT), false);

            health.verifyNoInteractions();
            verifyNoInteractions(casting);
        }

        @Test
        void temenir_shouldRecover_whenHeDrains() {
            final Attackable temenir = theOnly(TEMENIR);

            finishCast(temenir, 5297, player);
            health.verifyNoInteractions();
            finishCast(temenir, 5331, player);
            health.verify(() -> Health.giveHp(temenir, 5));
            when(temenir.isDead()).thenReturn(true);
            finishCast(temenir, 5331, player);
            health.verifyNoMoreInteractions();
        }

        @ParameterizedTest
        @ValueSource(strings = {"02a", "02b", "02c"})
        void link_shouldOpenItsPage(String page) {
            play.click(player, agent, "32372-" + page + ".htm");

            assertThat(play.pagesOf(player)).containsExactly("32372-" + page + ".htm");
        }
    }

    @Test
    void floor_shouldFillInTurns() {
        try (BusyMassWork work = new BusyMassWork()) {
            play.start();
            assertThat(standing).isEmpty();
            work.end();
        }

        assertThat(standing).hasSize(35);
    }
}
