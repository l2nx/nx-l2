/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TowerOfNaia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TowerOfNaiaTest {
    private static final int LOCK = 18_491;
    private static final int CONTROLLER = 18_492;
    private static final int WARD = 18_493;
    private static final int GHOST = 32_370;
    private static final int FIRST_MACHINE = 18_494;
    private static final int SECOND_MACHINE = 18_495;
    private static final int ENTRANCE = 18_250_001;
    private static final int EXIT = 18_250_002;

    private static final String BUTTON = "18492-05.htm";
    private static final Location INSIDE = new Location(-47_271, 246_098, -9_120);
    private static final Location OUTSIDE = new Location(16_110, 243_841, 11_616);

    private static final Duration SECOND = Duration.ofSeconds(1);
    private static final Duration AFTER_A_KILL = Duration.ofMinutes(5);
    private static final Duration AFTER_AN_ENTRY = Duration.ofMinutes(20);
    private static final Duration FIGHT = Duration.ofMinutes(5);

    // Per test, so that the end of a fight begun in one test does not come in another.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Casting casting = mock(Casting.class);
    private final Movements movements = mock(Movements.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Born> born = new ArrayList<>();
    private final Map<Integer, Npc> world = new HashMap<>();
    private final Map<Integer, List<Player>> inside = new HashMap<>();
    private final Map<Npc, Integer> zoneOf = new HashMap<>();
    private final Map<Integer, Boolean> openDoors = new HashMap<>();
    private final List<Player> sentAway = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private ScriptPlay play;
    private Player player;
    private int nextHandle = 1_000;
    private int monstersAtTheParting;

    private record Born(int npcId, Location place, Attackable npc) {}

    @BeforeEach
    void setUp() {
        stubTheWorld();
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = npc(call.getArgument(0));
            born.add(new Born(npc.getId(), call.getArgument(1), npc));
            return npc;
        });
        when(spawns.find(CONTROLLER)).thenAnswer(_ -> last(CONTROLLER));
        doAnswer(call -> {
                    final Npc gone = call.getArgument(0);
                    world.remove(gone.getObjectId());
                    Lives.end(gone);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new TowerOfNaia(casting, movements, new Parties(), spawns, speech, ScriptPlay.timers()));
        player = play.player();
        play.start();
    }

    private void stubTheWorld() {
        final MockedStatic<World> objects = mockStatic(World.class);
        objects.when(() -> World.findObject(anyInt())).thenAnswer(call -> world.get(call.<Integer>getArgument(0)));
        statics.add(objects);

        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt())).thenAnswer(call -> zone(call.getArgument(0)));
        final MockedStatic<ZoneManager> managers = mockStatic(ZoneManager.class);
        managers.when(ZoneManager::getInstance).thenReturn(manager);
        statics.add(managers);

        final MockedStatic<Doors> doors = mockStatic(Doors.class);
        doors.when(() -> Doors.get(anyInt())).thenAnswer(call -> door(call.getArgument(0)));
        doors.when(() -> Doors.open(any()))
                .thenAnswer(call -> openDoors.put(call.<Door>getArgument(0).getId(), true));
        doors.when(() -> Doors.close(any()))
                .thenAnswer(call -> openDoors.put(call.<Door>getArgument(0).getId(), false));
        statics.add(doors);

        final MockedStatic<Parting> partings = mockStatic(Parting.class);
        partings.when(() -> Parting.sendAway(any(), any(), any())).thenAnswer(call -> {
            final Predicate<Player> stillDue = call.getArgument(1);
            final Consumer<Player> piece = call.getArgument(2);
            for (Player leaving : call.<Iterable<Player>>getArgument(0)) {
                assertThat(stillDue.test(leaving)).isTrue();
                sentAway.add(leaving);
                piece.accept(leaving);
            }
            monstersAtTheParting = monsters().size();
            return null;
        });
        statics.add(partings);
    }

    private ZoneType zone(int zoneId) {
        final ZoneType zone = mock(ZoneType.class);
        final List<Player> players = inside.getOrDefault(zoneId, List.of());
        when(zone.getPlayersInside()).thenReturn(players);
        when(zone.isCharacterInZone(any())).thenAnswer(call -> players.contains(call.<Player>getArgument(0)));
        when(zone.isInsideZone(any())).thenAnswer(call -> zoneOf.getOrDefault(call.<Npc>getArgument(0), 0) == zoneId);
        return zone;
    }

    private static Door door(int doorId) {
        final Door door = mock(Door.class);
        when(door.getId()).thenReturn(doorId);
        return door;
    }

    @AfterEach
    void tearDown() {
        play.close();
        statics.forEach(MockedStatic::close);
    }

    private Attackable npc(int npcId) {
        final Attackable npc = play.npc(npcId);
        final int handle = nextHandle++;
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn(1_000.0);
        world.put(handle, npc);
        return npc;
    }

    private Attackable last(int npcId) {
        return born.stream()
                .filter(one -> one.npcId() == npcId)
                .map(Born::npc)
                .reduce((_, later) -> later)
                .orElseThrow();
    }

    private long count(int npcId) {
        return born.stream().filter(one -> one.npcId() == npcId).count();
    }

    private boolean isGone(Npc npc) {
        return !world.containsKey(npc.getObjectId());
    }

    private Party party(Player leader, Player... others) {
        final List<Player> members = new ArrayList<>(List.of(leader));
        members.addAll(List.of(others));
        final Party party = mock(Party.class);
        when(party.getLeader()).thenReturn(leader);
        when(party.getMembers()).thenReturn(members);
        members.forEach(member -> when(member.getParty()).thenReturn(party));
        return party;
    }

    private List<Attackable> monsters() {
        return born.stream()
                .filter(one -> (one.npcId() != LOCK) && (one.npcId() != CONTROLLER))
                .map(Born::npc)
                .toList();
    }

    @Nested
    class Entrance {
        private Attackable lock;
        private Attackable controller;

        @BeforeEach
        void findTheLock() {
            lock = last(LOCK);
            controller = last(CONTROLLER);
        }

        private void wound(double hp) {
            when(lock.getCurrentHp()).thenReturn(hp);
        }

        private void strike(double hp) {
            wound(hp);
            play.attack(player, lock, false);
        }

        private void assertLines(int count) {
            verify(speech, times(count))
                    .say(controller, NpcStringId.EMERGENCY_EMERGENCY_THE_OUTER_WALL_IS_WEAKENING_RAPIDLY);
        }

        private void assertWards(int count) {
            verify(spawns, times(count)).spawnMinion(lock, WARD);
        }

        private void assertShocks(int count) {
            verify(casting, times(count))
                    .cast(
                            eq(controller),
                            eq(player),
                            argThat(skill -> (skill.getSkillId() == 5_527) && (skill.getSkillLevel() == 1)));
        }

        @Test
        void start_shouldBringTheLockAndTheController() {
            assertThat(born)
                    .extracting(Born::npcId, Born::place)
                    .containsExactly(
                            tuple(LOCK, new Location(16_409, 244_438, 11_620, -1_048)),
                            tuple(CONTROLLER, new Location(16_608, 244_420, 11_620, 31_264)));
        }

        @Test
        void blow_shouldAlarmTheController_atEachTenthOfTheHealth() {
            strike(910);
            assertLines(0);
            strike(909);
            assertLines(1);
            strike(900);
            assertLines(1);
            strike(800);

            assertLines(2);
            assertWards(0);
        }

        @Test
        void blow_shouldPassOneMark_howeverFarTheHealthHasFallen() {
            for (int i = 0; i < 4; i++) {
                strike(50);
            }
            assertWards(0);
            strike(50);
            assertWards(1);
            for (int i = 0; i < 3; i++) {
                strike(50);
            }
            assertWards(1);
            strike(50);
            assertWards(3);
            assertLines(9);

            strike(50);

            assertLines(9);
        }

        @Test
        void blow_shouldDoNothing_atAnotherLock() {
            final Attackable another = npc(LOCK);
            when(another.getCurrentHp()).thenReturn(100.0);

            play.attack(player, another, false);

            verifyNoInteractions(speech);
        }

        @Test
        void blow_shouldDoNothing_withoutAController() {
            when(spawns.find(CONTROLLER)).thenReturn(null);
            strike(500);
            verifyNoInteractions(speech);
            when(spawns.find(CONTROLLER)).thenReturn(controller);

            strike(900);

            assertLines(1);
        }

        @Test
        void kill_shouldBringTheNextLock_fiveMinutesLaterAndWhole() {
            strike(900);
            strike(800);
            play.kill(player, lock);

            play.pass(AFTER_A_KILL.minus(SECOND));
            assertThat(count(LOCK)).isEqualTo(1);
            play.pass(SECOND);
            assertThat(count(LOCK)).isEqualTo(2);
            lock = last(LOCK);
            strike(900);

            assertLines(3);
        }

        @Test
        void controller_shouldShowWhetherThereIsALock() {
            play.firstTalk(player, controller);
            play.kill(player, lock);
            play.firstTalk(player, controller);

            assertThat(play.pagesOf(player)).containsExactly("18492-01.htm", "18492-02.htm");
        }

        @Test
        void button_shouldShock_untilTheLockIsBroken() {
            when(lock.getMaxHp()).thenReturn(1_009);
            wound(100.5);
            play.click(player, controller, BUTTON);
            assertThat(play.pagesOf(player)).isEmpty();
            assertShocks(1);

            wound(100);
            play.click(player, controller, BUTTON);

            assertThat(play.pagesOf(player)).containsExactly(BUTTON);
            assertShocks(1);
        }

        @Test
        void button_shouldShock_withoutALock() {
            play.kill(player, lock);

            play.click(player, controller, BUTTON);

            assertShocks(1);
        }

        @Test
        void entry_shouldDoNothing_withoutABrokenLock() {
            wound(101);
            play.click(player, controller, "teleport");
            play.kill(player, lock);
            play.click(player, controller, "teleport");

            verifyNoInteractions(movements, casting);
        }

        @Test
        void entry_shouldLetInWhoIsAlone_andTakeTheLockAwayForTwentyMinutes() {
            wound(100);

            play.click(player, controller, "teleport");

            verify(movements).teleport(player, INSIDE);
            assertThat(isGone(lock)).isTrue();
            play.firstTalk(player, controller);
            assertThat(play.pagesOf(player)).containsExactly("18492-02.htm");
            play.pass(AFTER_AN_ENTRY.minus(SECOND));
            assertThat(count(LOCK)).isEqualTo(1);
            play.pass(SECOND);
            assertThat(count(LOCK)).isEqualTo(2);
        }

        @Test
        void entry_shouldTakeTheLockAwayForTwentyMinutes_whenItsDeathIsToldAfterwards() {
            wound(100);
            play.click(player, controller, "teleport");

            play.kill(player, lock);

            play.pass(AFTER_AN_ENTRY.minus(SECOND));
            assertThat(count(LOCK)).isEqualTo(1);
            play.pass(SECOND);
            assertThat(count(LOCK)).isEqualTo(2);
        }

        @Test
        void entry_shouldLetInTheMembersWhoAreNear() {
            final Player leader = play.player();
            final Player near = play.player();
            final Player far = play.player();
            party(leader, player, near, far);
            when(leader.getX()).thenReturn(3_000);
            when(near.getZ()).thenReturn(2_000);
            when(far.getZ()).thenReturn(2_001);
            wound(100);

            play.click(player, controller, "teleport");

            verify(movements).teleportNear(player, INSIDE);
            verify(movements).teleportNear(near, INSIDE);
            verify(movements, times(2)).teleportNear(any(), any());
            assertThat(isGone(lock)).isTrue();
        }

        @Test
        void entry_shouldShock_whenTheLeaderIsTooFarAway() {
            final Player leader = play.player();
            party(leader, player);
            when(leader.getX()).thenReturn(3_001);
            wound(100);

            play.click(player, controller, "teleport");

            assertShocks(1);
            verifyNoInteractions(movements);
            assertThat(isGone(lock)).isFalse();
        }

        @Test
        void ghost_shouldTellOfTheCore() {
            play.click(player, GHOST, "32370-03a.htm");
            play.click(player, GHOST, "32370-03b.htm");

            assertThat(play.pagesOf(player)).containsExactly("32370-03a.htm", "32370-03b.htm");
        }
    }

    @Nested
    class Rooms {
        private void flip(Player who, int machine) {
            final int before = born.size();
            play.click(who, machine, "go");
            born.subList(before, born.size()).forEach(one -> zoneOf.put(one.npc(), zoneBehind(machine)));
        }

        private int zoneBehind(int machine) {
            return 200_020 + machine - FIRST_MACHINE;
        }

        private void slay(Attackable monster) {
            when(monster.isDead()).thenReturn(true);
            play.kill(player, monster);
        }

        private boolean isOpen(int door) {
            return openDoors.get(door);
        }

        @ParameterizedTest(name = "machine {0}")
        @CsvSource({
            "18494, 200020, 18250001, 18250002, 6, 22393 22394",
            "18495, 200021, 18250003, 18250004, 8, 22439",
            "18496, 200022, 18250005, 18250006, 4, 22441 22442",
            "18497, 200023, 18250007, 18250008, 8, 22440",
            "18498, 200024, 18250009, 18250010, 6, 22393 22394 22411",
            "18499, 200025, 18250011, 18250101, 2, 22395",
            "18500, 200026, 18250013, 18250014, 7, 22393 22394 22412",
            "18501, 200027, 18250015, 18250102, 2, 22395",
            "18502, 200028, 18250017, 18250018, 5, 22441",
            "18503, 200029, 18250019, 18250103, 2, 22395",
            "18504, 200030, 18250021, 18250022, 6, 22413",
            "18505, 200031, 18250023, 18250024, 12, 18490"
        })
        void room_shouldShutThePartyIn_untilTheLastMonsterIsSlain(
                int machine, int zone, int entrance, int exit, int count, String kinds) {
            party(player);
            inside.put(zone, List.of(play.player()));
            assertThat(isOpen(entrance)).isTrue();
            assertThat(isOpen(exit)).isFalse();

            flip(player, machine);

            assertThat(sentAway).isEqualTo(inside.get(zone));
            assertThat(isOpen(entrance)).isFalse();
            final List<Attackable> monsters = monsters();
            assertThat(monsters).hasSize(count);
            assertThat(monsters)
                    .extracting(Npc::getId)
                    .containsOnly(Arrays.stream(kinds.split(" "))
                            .map(Integer::valueOf)
                            .toArray(Integer[]::new));
            monsters.subList(1, count).forEach(this::slay);
            assertThat(isOpen(exit)).isFalse();
            slay(monsters.getFirst());

            assertThat(isOpen(exit)).isTrue();
            assertThat(isOpen(entrance)).isFalse();
        }

        @Test
        void machine_shouldAskForAParty() {
            play.firstTalk(player, npc(FIRST_MACHINE));
            flip(player, FIRST_MACHINE);

            verify(player, times(2)).tell(MessageKey.YOU_MUST_BE_IN_A_PARTY_IN_ORDER_TO_OPERATE_THE_MACHINE);
            assertThat(play.pagesOf(player)).isEmpty();
            assertThat(monsters()).isEmpty();
        }

        @Test
        void machine_shouldShowItsSwitchToAParty_whileTheRoomIsFree() {
            party(player);
            play.firstTalk(player, npc(FIRST_MACHINE));
            assertThat(play.pagesOf(player)).containsExactly("manager.htm");
            flip(player, FIRST_MACHINE);
            monsters().forEach(this::slay);

            play.firstTalk(player, npc(FIRST_MACHINE));
            flip(player, FIRST_MACHINE);

            assertThat(play.pagesOf(player)).hasSize(1);
            assertThat(monsters()).hasSize(6);
        }

        @Test
        void machine_shouldSendStrangersOut_beforeTheFirstMonsterComes() {
            final Player mate = play.player();
            party(player, mate);
            final Player alone = play.player();
            final Player stranger = play.player();
            party(stranger);
            inside.put(zoneBehind(FIRST_MACHINE), List.of(player, mate, alone, stranger));

            flip(player, FIRST_MACHINE);

            assertThat(sentAway).containsExactly(alone, stranger);
            assertThat(monstersAtTheParting).isZero();
            verify(movements).teleport(alone, OUTSIDE);
            verify(movements).teleport(stranger, OUTSIDE);
        }

        @Test
        void exit_shouldStayClosed_whenSomebodyElseIsSlain() {
            party(player);
            flip(player, FIRST_MACHINE);
            final List<Attackable> monsters = monsters();
            monsters.subList(1, 6).forEach(this::slay);
            final Attackable stranger = npc(monsters.getFirst().getId());
            zoneOf.put(stranger, zoneBehind(FIRST_MACHINE));

            slay(stranger);
            zoneOf.remove(monsters.getFirst());
            slay(monsters.getFirst());

            assertThat(isOpen(EXIT)).isFalse();
        }

        @Test
        void endOfTheFight_shouldMakeTheRoomReadyForTheNextParty() {
            party(player);
            inside.put(zoneBehind(FIRST_MACHINE), List.of(player));
            flip(player, FIRST_MACHINE);
            final List<Attackable> monsters = monsters();
            slay(monsters.get(0));
            final Attackable stranger = npc(LOCK);
            world.put(monsters.get(1).getObjectId(), stranger);

            play.pass(FIGHT.minus(SECOND));
            assertThat(sentAway).isEmpty();
            play.pass(SECOND);

            assertThat(sentAway).containsExactly(player);
            assertThat(isOpen(ENTRANCE)).isTrue();
            assertThat(isOpen(EXIT)).isFalse();
            assertThat(monsters.subList(2, 6)).allMatch(TowerOfNaiaTest.this::isGone);
            verify(spawns, never()).despawn(monsters.get(0));
            verify(spawns, never()).despawn(stranger);

            flip(player, FIRST_MACHINE);
            final List<Attackable> next = monsters().subList(6, 12);
            next.subList(0, 5).forEach(this::slay);
            slay(monsters.get(5));
            assertThat(isOpen(EXIT)).as("of the fight before").isFalse();
            slay(next.get(5));
            assertThat(isOpen(EXIT)).isTrue();
        }

        @Test
        void dead_shouldNotBeTakenAway_whenTheirKillIsNotToldYet() {
            party(player);
            flip(player, FIRST_MACHINE);
            when(monsters().getFirst().isDead()).thenReturn(true);

            play.pass(FIGHT);

            verify(spawns, never()).despawn(monsters().getFirst());
        }

        @ParameterizedTest(name = "a lock slain meanwhile: {0}")
        @ValueSource(booleans = {false, true})
        void twoFights_shouldEndEachAtItsOwnTime(boolean lockIsSlain) {
            party(player);
            flip(player, FIRST_MACHINE);
            play.pass(Duration.ofMinutes(2));
            flip(player, SECOND_MACHINE);
            final List<Attackable> first = monsters().subList(0, 6);
            final List<Attackable> second = monsters().subList(6, 14);
            if (lockIsSlain) {
                play.kill(player, last(LOCK));
            }

            play.pass(Duration.ofMinutes(3));
            assertThat(first).allMatch(TowerOfNaiaTest.this::isGone);
            assertThat(second).noneMatch(TowerOfNaiaTest.this::isGone);
            play.pass(Duration.ofMinutes(2));

            assertThat(second).allMatch(TowerOfNaiaTest.this::isGone);
        }
    }
}
