/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction.MountedTroops;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceReenterType;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00693_DefeatingDragonkinRemnants.Q00693_DefeatingDragonkinRemnants;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.REFLECTION")
class MountedTroopTest {
    private static final int EDRIC = 32_527;
    private static final int MACHINE = 18_703;
    private static final int TEMPORARY_TELEPORTER = 32_602;
    private static final int INFANTRY = 18_786;
    private static final int MAGIC_SOLDIER = 18_789;
    private static final int CHAMBERLAINS = 123;
    private static final int[] TROOPS = IntStream.rangeClosed(18_783, 18_790).toArray();
    private static final int[] DOORS = {12_240_001, 12_240_002};

    private static final Location ENTRANCE = new Location(-242_754, 219_982, -10_011);
    private static final String GOOD_LUCK = "32527-entrance.html";
    private static final String ONCE_A_DAY = "32527-instance-lock.html";

    private final Quests quests = mock(Quests.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final Map<Player, QuestProgress> progress = new HashMap<>();
    private final Map<Npc, Location> places = new HashMap<>();
    /** By the run and the number of the door. */
    private final Map<List<Integer>, Door> doors = new HashMap<>();

    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Doors> doorMoves;
    private MockedStatic<Reentries> locks;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;

    @BeforeEach
    void setUp() {
        final Random dice = new Random(693);
        bindings.add(
                FixedClockBinding.bind(new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC), () -> dice));
        bindings.add(ChangedSetting.of(GameSettings.REFLECTION, "closes-after=7m"));
        doorMoves = bind(mockStatic(Doors.class));
        locks = bind(mockStatic(Reentries.class));
        stage = bind(new DungeonStage());
        play = stage.play(new MountedTroop(new Reflections(), quests, new Parties(), stage.spawns(), ai, movements));
        doAnswer(call -> {
                    final Attackable npc = stage.bring(call.getArgument(0), call.getArgument(2));
                    when(npc.isSpawned()).thenReturn(true);
                    places.put(npc, call.getArgument(1));
                    return npc;
                })
                .when(stage.spawns())
                .spawn(anyInt(), any(), anyInt());
        final InstanceManager manager = InstanceManager.getInstance();
        IntStream.rangeClosed(123, 126).forEach(template -> {
            final List<Instance> halls = List.of(hall(manager, template), hall(manager, template));
            when(manager.createDynamicInstance(template)).thenReturn(halls.getFirst(), halls.getLast());
        });
        leader = person("Leona");
        member = person("Marcus");
    }

    private <T extends AutoCloseable> T bind(T binding) {
        bindings.add(binding);
        return binding;
    }

    private Instance hall(InstanceManager manager, int template) {
        final Instance hall = manager.createDynamicInstance(template);
        when(hall.getReenterType()).thenReturn(InstanceReenterType.ON_ENTER);
        for (int id : DOORS) {
            final Door door = mock(Door.class);
            doors.put(List.of(hall.getId(), id), door);
            when(hall.getDoor(id)).thenReturn(door);
        }
        return hall;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    /** On the quest. */
    private Player person(String name) {
        final Player person = stage.player(name);
        final QuestProgress own = mock(QuestProgress.class);
        when(own.isStarted()).thenReturn(true);
        when(quests.of(person, Q00693_DefeatingDragonkinRemnants.class)).thenReturn(own);
        progress.put(person, own);
        return person;
    }

    private void leaveTheQuest(Player person) {
        when(progress.get(person).isStarted()).thenReturn(false);
    }

    private void choose(Player player, String troop) {
        play.click(player, play.npc(EDRIC), troop);
        // The others come in turns.
        play.pass(Duration.ofMillis(1));
    }

    private int enter(String troop) {
        stage.party(leader, member);
        choose(leader, troop);
        assertThat(leader.getInstanceId()).isPositive();
        return leader.getInstanceId();
    }

    private static Instance hallOf(int run) {
        return InstanceManager.getInstance().getInstance(run);
    }

    private List<Attackable> npcs(int run, int... npcIds) {
        return stage.npcs(npcIds).filter(npc -> npc.getInstanceId() == run).toList();
    }

    private void assertDoorsOpened(int run, int times) {
        for (int id : DOORS) {
            doorMoves.verify(() -> Doors.open(doors.get(List.of(run, id))), times(times));
        }
    }

    private void assertHasWon(Player player, boolean hasWon) {
        verify(progress.get(player), hasWon ? times(1) : never()).set(Q00693_DefeatingDragonkinRemnants.WON, 1);
    }

    @Nested
    class Entry {
        @ParameterizedTest(name = "{0}")
        @CsvSource({"chamberlains, 123, 1", "soldiers, 124, 2", "warriors, 125, 3", "greatWarriors, 126, 4"})
        void troop_shouldFightTheWholeParty_onceADay(String troop, int template, int difficulty) {
            final int run = enter(troop);

            assertThat(hallOf(run).getTemplateId()).isEqualTo(template);
            verify(leader).teleToLocation(ENTRANCE, run, 0);
            verify(member).teleToLocation(ENTRANCE, run, 0);
            locks.verify(() -> Reentries.lockAll(InstanceManager.getInstance().getWorld(run)));
            assertThat(play.pagesOf(leader)).containsExactly(GOOD_LUCK);
            progress.values().forEach(own -> {
                verify(own).set(Q00693_DefeatingDragonkinRemnants.DIFFICULTY, difficulty);
                verify(own).set(Q00693_DefeatingDragonkinRemnants.MEMBERS, 2);
                verify(own).set(Q00693_DefeatingDragonkinRemnants.WON, 0);
            });
        }

        @Test
        void who_shouldReadWhy_whenThereIsNoParty() {
            choose(leader, "chamberlains");

            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            assertNobodyEntered();
        }

        @Test
        void member_shouldReadThatTheLeaderHasToAsk() {
            stage.party(leader, member);

            choose(member, "chamberlains");

            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            assertNobodyEntered();
        }

        @ParameterizedTest(name = "a party of {0}")
        @CsvSource({"9, true", "10, false"})
        void party_shouldBeOfNineAtMost(int members, boolean enters) {
            stage.party(
                    leader,
                    IntStream.range(1, members)
                            .mapToObj(number -> person("fighter" + number))
                            .toArray(Player[]::new));

            choose(leader, "chamberlains");

            assertThat(leader.getInstanceId() > 0).isEqualTo(enters);
            verify(leader, enters ? never() : times(1))
                    .tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
        }

        @Test
        void leader_shouldReadWhoIsBelowLevel75() {
            when(member.getLevel()).thenReturn(74);

            assertMarcusKeepsThePartyOut(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
        }

        @Test
        void leader_shouldReadWhoIsFarFromTheLeader() {
            when(member.getX()).thenReturn(1_001);

            assertMarcusKeepsThePartyOut(
                    MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
        }

        @Test
        void leader_shouldReadWhoHasFoughtToday_andWhenTheDayEnds() {
            locks.when(() -> Reentries.lockedNow(member)).thenReturn(List.of(CHAMBERLAINS));

            assertMarcusKeepsThePartyOut(MessageKey.C1_MAY_NOT_RE_ENTER_YET);
            assertThat(play.pagesOf(leader)).containsExactly(ONCE_A_DAY);
        }

        @Test
        void battleOfAnotherTroop_shouldNotKeepThePartyOut() {
            locks.when(() -> Reentries.lockedNow(member)).thenReturn(List.of(CHAMBERLAINS));

            enter("soldiers");

            assertThat(play.pagesOf(leader)).containsExactly(GOOD_LUCK);
        }

        private void assertMarcusKeepsThePartyOut(MessageKey reason) {
            stage.party(leader, member);

            choose(leader, "chamberlains");

            verify(leader).tell(MessageShown.builder(reason).player("Marcus").build());
            assertNobodyEntered();
        }

        @Test
        void whoIsOnAFlyingMount_shouldKeepThePartyOut_andIsTheOnlyOneToRead() {
            when(member.isFlyingMounted()).thenReturn(true);
            stage.party(leader, member);

            choose(leader, "chamberlains");

            verify(member).tell(MessageKey.YOU_CANNOT_ENTER_A_SEED_WHILE_IN_A_FLYING_TRANSFORMATION_STATE);
            verify(leader, never()).tell(any(MessageKey.class));
            assertNobodyEntered();
        }

        @Test
        void whoIsNotOnTheQuest_shouldStayOutside_andCountsAsAMember() {
            leaveTheQuest(member);

            enter("chamberlains");

            assertThat(member.getInstanceId()).isZero();
            verify(progress.get(member), never()).set(any(), anyInt());
            verify(progress.get(leader)).set(Q00693_DefeatingDragonkinRemnants.MEMBERS, 2);
        }

        @Test
        void nothing_shouldHappen_whenTheLeaderIsNotOnTheQuest() {
            leaveTheQuest(leader);
            stage.party(leader, member);

            choose(leader, "chamberlains");

            assertNobodyEntered();
            verify(leader, never()).tell(any(MessageKey.class));
            assertThat(play.pagesOf(leader)).isEmpty();
        }

        @Test
        void leader_shouldComeBackToTheBattle_withoutBeginningItAnew() {
            final int run = enter("chamberlains");
            stage.put(leader, 0);

            choose(leader, "chamberlains");

            assertThat(leader.getInstanceId()).isEqualTo(run);
            assertThat(npcs(run, MACHINE)).hasSize(1);
            verify(progress.get(leader)).set(Q00693_DefeatingDragonkinRemnants.WON, 0);
        }

        private void assertNobodyEntered() {
            assertThat(leader.getInstanceId()).isZero();
            assertThat(member.getInstanceId()).isZero();
            assertThat(stage.idsOfAll()).isEmpty();
        }
    }

    @Nested
    class Halls {
        private static final int[][] FIRST = {{-240_766, -239_487}, {219_059, 220_889}, {-10_178, -9_978}};
        private static final int[][] SECOND = {{-239_034, -238_340}, {219_065, 220_890}, {-10_175, -9_975}};

        /** The doorman comes first, the troops of the first hall before those of the second. */
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "chamberlains, 18786, 3x18786 3x18789, 3x18786 2x18789",
            "soldiers, 18786, 4x18785 3x18786 3x18789, 4x18786 3x18789",
            "warriors, 18785, 1x18785 3x18786 2x18790 3x18784 1x18783, 3x18784 3x18788 1x18786",
            "greatWarriors, 18783, 2x18790 2x18787 2x18784 3x18783, 2x18787 5x18785 2x18784"
        })
        void troops_shouldStandAnywhereInTheirHall(String troop, int doorman, String first, String second) {
            final List<Attackable> troops = npcs(enter(troop), TROOPS);

            assertThat(troops.getFirst().getId()).isEqualTo(doorman);
            assertThat(places.get(troops.getFirst())).isEqualTo(new Location(-239_504, 219_984, -10_112, 32_767));
            final List<Integer> expectedFirst = idsOf(first);
            final List<Integer> expectedSecond = idsOf(second);
            final List<Attackable> inTheHalls = troops.subList(1, troops.size());
            assertThat(inTheHalls)
                    .extracting(Npc::getId)
                    .containsExactlyElementsOf(Stream.concat(expectedFirst.stream(), expectedSecond.stream())
                            .toList());
            inTheHalls.subList(0, expectedFirst.size()).forEach(npc -> assertStandsIn(FIRST, npc));
            inTheHalls.subList(expectedFirst.size(), inTheHalls.size()).forEach(npc -> assertStandsIn(SECOND, npc));
            assertThat(inTheHalls.stream().map(places::get).map(Location::getHeading))
                    .doesNotHaveDuplicates();
        }

        private static List<Integer> idsOf(String groups) {
            return Arrays.stream(groups.split(" "))
                    .map(group -> group.split("x"))
                    .flatMap(group ->
                            Stream.generate(() -> Integer.valueOf(group[1])).limit(Integer.parseInt(group[0])))
                    .toList();
        }

        private void assertStandsIn(int[][] hall, Npc npc) {
            final Location place = places.get(npc);
            assertThat(place.getX()).isBetween(hall[0][0], hall[0][1]);
            assertThat(place.getY()).isBetween(hall[1][0], hall[1][1]);
            assertThat(place.getZ()).isBetween(hall[2][0], hall[2][1]);
        }

        @Test
        void machine_shouldStandStill_andATeleporterAtTheEntrance() {
            final int run = enter("chamberlains");

            final Attackable machine = npcs(run, MACHINE).getFirst();
            assertThat(places.get(machine)).isEqualTo(new Location(-238_320, 219_983, -10_112));
            verify(ai).pause(machine);
            verify(movements).immobilize(machine);
            assertThat(places.get(npcs(run, TEMPORARY_TELEPORTER).getFirst())).isEqualTo(ENTRANCE);
        }

        @Test
        void doorman_shouldOpenTheSecondHall_twoSecondsAfterHisDeath() {
            final int run = enter("chamberlains");
            stage.kill(leader, npcs(run, INFANTRY).getFirst());

            play.pass(Duration.ofMillis(1_999));
            assertDoorsOpened(run, 0);
            play.pass(Duration.ofMillis(1));
            assertDoorsOpened(run, 1);
        }

        @Test
        void othersOfHisKind_shouldOpenNothing() {
            final int run = enter("chamberlains");

            npcs(run, INFANTRY).stream().skip(1).forEach(soldier -> stage.kill(leader, soldier));
            play.pass(Duration.ofSeconds(10));

            assertDoorsOpened(run, 0);
        }
    }

    @Nested
    class Victory {
        @Test
        void troops_shouldGoWithTheMachine_butNotTheDeadAndTheTeleporter() {
            final int run = enter("chamberlains");
            final Attackable dead = npcs(run, MAGIC_SOLDIER).getFirst();
            stage.kill(leader, dead);
            final List<Attackable> alive =
                    npcs(run, TROOPS).stream().filter(npc -> npc != dead).toList();
            findBodiesToo(run);

            stage.kill(leader, npcs(run, MACHINE).getFirst());

            alive.forEach(npc -> verify(stage.spawns()).despawn(npc));
            verify(stage.spawns(), times(alive.size())).despawn(any());
        }

        private void findBodiesToo(int run) {
            final Instance hall = hallOf(run);
            doAnswer(call -> {
                        final int[] wanted = call.getArgument(1);
                        call.<List<Object>>getArgument(3).addAll(npcs(run, wanted));
                        return null;
                    })
                    .when(hall)
                    .collectNpcs(any(), any(int[].class), eq(false), any());
        }

        @Test
        void hall_shouldCloseSoon_orWithTheLastWhoLeaves() {
            final int run = enter("chamberlains");

            stage.kill(leader, npcs(run, MACHINE).getFirst());

            verify(hallOf(run)).setDuration(420_000);
            verify(hallOf(run)).setEmptyDestroyTime(0);
        }

        @Test
        void victory_shouldBeOfEverybodyLetInAndInside_whateverTheirParty() {
            final Player outside = person("Olaf");
            final Player withoutTheQuest = person("Petra");
            final Player neverLetIn = person("Quentin");
            stage.party(leader, member, outside, withoutTheQuest);
            choose(leader, "chamberlains");
            final int run = leader.getInstanceId();
            stage.put(outside, 0);
            stage.put(neverLetIn, run);
            leaveTheQuest(withoutTheQuest);
            when(member.getParty()).thenReturn(null);

            stage.kill(neverLetIn, npcs(run, MACHINE).getFirst());

            assertHasWon(leader, true);
            assertHasWon(member, true);
            assertHasWon(outside, false);
            assertHasWon(withoutTheQuest, false);
            assertHasWon(neverLetIn, false);
        }
    }

    @Test
    void battles_shouldBeNothingToEachOther() {
        final int run = enter("chamberlains");
        final Player otherLeader = person("Ruth");
        stage.party(otherLeader, person("Simon"));
        choose(otherLeader, "chamberlains");
        final int other = otherLeader.getInstanceId();
        assertThat(other).isPositive().isNotEqualTo(run);

        stage.kill(otherLeader, npcs(other, INFANTRY).getFirst());
        stage.kill(otherLeader, npcs(other, MACHINE).getFirst());
        play.pass(Duration.ofSeconds(2));

        assertDoorsOpened(other, 1);
        assertDoorsOpened(run, 0);
        assertHasWon(otherLeader, true);
        assertHasWon(leader, false);
        verify(hallOf(run), never()).setDuration(anyInt());
        npcs(run, TROOPS).forEach(npc -> verify(stage.spawns(), never()).despawn(npc));
    }
}
