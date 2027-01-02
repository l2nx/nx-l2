/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.ChambersOfDelusion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

/** The groups of the templates stand for themselves with a few of their NPCs; {@code DelusionChamberTemplatesTest} knows all of them. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ChambersOfDelusionTest {
    private static final int MARK = 15_311;
    private static final int INVADER = 22_708;
    private static final Duration A_MOMENT = Duration.ofMillis(1);
    private static final Duration A_MINUTE = Duration.ofMinutes(1);
    private static final Duration SHORTEST_WAIT = Duration.ofSeconds(480);
    private static final Duration QUAKE = Duration.ofSeconds(5);

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private enum Chamber {
        EAST(127, 32_658, 32_664, 25_690, 18_838, """
                -122368 -218972 -6720, -122352 -218044 -6720, -122368 -220220 -6720, -121440 -218444 -6720,
                -121424 -220124 -6720"""),
        WEST(128, 32_659, 32_669, 25_691, 18_838, """
                -108960 -218892 -6720, -108976 -218028 -6720, -108960 -220204 -6720, -108032 -218428 -6720,
                -108032 -220140 -6720"""),
        SOUTH(129, 32_660, 32_674, 25_692, 18_838, """
                -122368 -207820 -6720, -122368 -206940 -6720, -122368 -209116 -6720, -121456 -207356 -6720,
                -121440 -209004 -6720"""),
        NORTH(130, 32_661, 32_679, 25_693, 18_838, """
                -108976 -207772 -6720, -108976 -206972 -6720, -108960 -209164 -6720, -108048 -207340 -6720,
                -108048 -209020 -6720"""),
        SQUARE(131, 32_662, 32_684, 25_694, 18_820, """
                -122368 -153388 -6688, -122368 -152524 -6688, -120480 -155116 -6688, -120480 -154236 -6688,
                -121440 -151212 -6688, -120464 -152908 -6688, -122368 -154700 -6688, -121440 -152908 -6688,
                -121440 -154572 -6688"""),
        TOWER(132, 32_663, 32_693, 25_695, 18_823, """
                -108976 -153372 -6688, -108960 -152524 -6688, -107088 -155052 -6688, -107104 -154236 -6688,
                -108048 -151244 -6688, -107088 -152956 -6688, -108992 -154604 -6688, -108032 -152892 -6688,
                -108048 -154572 -6688""");

        private final int template;
        private final int guardian;
        private final int firstManager;
        private final int aenkinel;
        private final int chest;
        private final List<Location> rooms;

        Chamber(int template, int guardian, int firstManager, int aenkinel, int chest, String rooms) {
            this.template = template;
            this.guardian = guardian;
            this.firstManager = firstManager;
            this.aenkinel = aenkinel;
            this.chest = chest;
            this.rooms = Arrays.stream(rooms.split(","))
                    .map(room -> Arrays.stream(room.strip().split(" "))
                            .mapToInt(Integer::parseInt)
                            .toArray())
                    .map(room -> new Location(room[0], room[1], room[2]))
                    .toList();
        }

        private int raidRoom() {
            return rooms.size() - 1;
        }

        /** One in each room, that of the raid among them. */
        private int[] managers() {
            return IntStream.range(0, rooms.size())
                    .map(room -> firstManager + room)
                    .toArray();
        }
    }

    private final RandomGenerator dice = mock(RandomGenerator.class);
    private final ManualGameClock clock = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final Movements movements = mock(Movements.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final Items items = mock(Items.class);
    private final Drops drops = mock(Drops.class);
    private final ScriptEvents events = mock(ScriptEvents.class);
    private final Death death = mock(Death.class);
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Reentries> locks;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;
    private Party party;

    @BeforeEach
    void setUp() {
        bindings.add(FixedClockBinding.bind(clock, () -> dice));
        locks = mockStatic(Reentries.class);
        bindings.add(locks);
        stage = new DungeonStage();
        bindings.add(stage);
        play = stage.play(new ChambersOfDelusion(
                new Reflections(), new Parties(), movements, casting, speech, items, drops, events, death));
        doAnswer(call -> {
                    final Player led = call.getArgument(0);
                    stage.put(led, call.<Location>getArgument(1).getInstanceId());
                    return null;
                })
                .when(movements)
                .teleportNear(any(), any());
        leader = stage.player("Leona");
        member = stage.player("Marcus");
        party = stage.party(leader, member);
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private void pass(Duration time) {
        clock.advance(time);
        stage.pass(time);
    }

    private void waitForTheChange() {
        pass(SHORTEST_WAIT.minus(QUAKE));
        pass(QUAKE);
    }

    /** Into the second room of the list. */
    private int enter(Chamber chamber) {
        return enter(leader, chamber);
    }

    private int enter(Player asking, Chamber chamber) {
        when(dice.nextInt(chamber.raidRoom())).thenReturn(1, 0);
        return ask(asking, chamber);
    }

    private int ask(Player asking, Chamber chamber) {
        furnish(chamber);
        play.talk(asking, chamber.guardian);
        assertThat(asking.getInstanceId()).isPositive();
        return asking.getInstanceId();
    }

    private void furnish(Chamber chamber) {
        stage.group(
                "general",
                IntStream.concat(IntStream.of(chamber.managers()), IntStream.of(chamber.aenkinel))
                        .toArray());
        stage.group("monsters", INVADER);
        stage.group("boxes", chamber.chest, chamber.chest);
    }

    private static Instance instanceOf(int run) {
        return InstanceManager.getInstance().getInstance(run);
    }

    private Attackable inside(int run, int npcId) {
        return stage.npcs(npcId)
                .filter(npc -> npc.getInstanceId() == run)
                .findFirst()
                .orElseThrow();
    }

    private void click(Player player, Chamber chamber, String link) {
        play.click(player, inside(player.getInstanceId(), chamber.firstManager), link);
    }

    private void holdsAMark(Player player) {
        when(items.has(player, MARK)).thenReturn(true);
    }

    private static void standsAt(Player player, Location place) {
        when(player.getX()).thenReturn(place.getX());
        when(player.getY()).thenReturn(place.getY());
        when(player.getZ()).thenReturn(place.getZ());
    }

    /** Once since the last time this was asked. */
    private void isLedTo(Player player, Chamber chamber, int room) {
        final Location place = chamber.rooms.get(room);
        verify(movements)
                .teleportNear(
                        player, new Location(place.getX(), place.getY(), place.getZ(), 0, player.getInstanceId()));
        clearInvocations(movements);
    }

    private void isNotLed(Player player) {
        verify(movements, never()).teleportNear(eq(player), any());
    }

    private static boolean belongsTo(int run, Player player) {
        return WorldLoopExtension.callInPass(
                () -> InstanceManager.getInstance().getWorld(run).isAllowed(player));
    }

    private static List<EarthquakeFelt> quakesOf(Player player) {
        final ArgumentCaptor<EarthquakeFelt> felt = ArgumentCaptor.forClass(EarthquakeFelt.class);
        verify(player, atLeast(0)).tell(felt.capture());
        return felt.getAllValues();
    }

    @Nested
    class Entry {
        @ParameterizedTest
        @EnumSource
        void guardian_shouldLetThePartyInto_anyRoomButThatOfTheRaid(Chamber chamber) {
            final int rooms = chamber.raidRoom();
            for (int drawn = 0; drawn < rooms; drawn++) {
                when(dice.nextInt(rooms)).thenReturn(drawn);

                final int run = ask(leader, chamber);

                assertThat(instanceOf(run).getTemplateId()).isEqualTo(chamber.template);
                for (Player entering : List.of(leader, member)) {
                    verify(entering).teleToLocation(chamber.rooms.get(drawn), run, 0);
                }
                stage.close(instanceOf(run));
            }
        }

        @Test
        void leader_shouldReadWhatIsMissing_alsoAGameMaster() {
            when(leader.isGM()).thenReturn(true);
            when(leader.getParty()).thenReturn(null);
            play.talk(leader, Chamber.EAST.guardian);
            when(member.isGM()).thenReturn(true);
            play.talk(member, Chamber.EAST.guardian);

            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            assertThat(stage.templatesOfTheRuns()).isEmpty();
            verifyNoInteractions(items);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "below level 80, C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY",
            "far from the leader, C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED",
            "in the great chamber since the last reset, C1_MAY_NOT_RE_ENTER_YET"
        })
        void member_shouldKeepEverybodyOut_whenIt(String is, MessageKey reason) {
            when(member.getLevel()).thenReturn(is.startsWith("below") ? 79 : 80);
            when(member.getX()).thenReturn(is.startsWith("far") ? 1_001 : 1_000);
            locks.when(() -> Reentries.lockedNow(member))
                    .thenReturn(is.startsWith("in") ? List.of(Chamber.SQUARE.template) : List.of());

            play.talk(leader, Chamber.SQUARE.guardian);

            verify(leader).tell(MessageShown.builder(reason).player("Marcus").build());
            assertThat(stage.templatesOfTheRuns()).isEmpty();
            verifyNoInteractions(items);
        }

        @Test
        void party_shouldHaveOneMark_withItsLeader() {
            enter(Chamber.EAST);

            verify(items).takeAll(leader, MARK);
            verify(items).takeAll(member, MARK);
            verify(items).give(leader, MARK, 1);
            verifyNoMoreInteractions(items);
        }

        @Test
        void return_shouldCallNoMonsters_andGiveNoMark() {
            final int run = enter(Chamber.EAST);
            stage.put(leader, 0);
            clearInvocations(leader);

            play.talk(leader, Chamber.EAST.guardian);

            verify(leader).teleToLocation(Chamber.EAST.rooms.get(1), run, 0);
            verify(instanceOf(run)).spawnGroupInTurn(eq("monsters"), any(), any());
            assertThat(stage.calledGroups()).containsExactly("monsters");
            verify(items).give(leader, MARK, 1);
        }

        @Test
        void member_shouldComeBack_toWhereThePartyIsByNow() {
            final int run = enter(Chamber.EAST);
            stage.put(member, 0);
            holdsAMark(leader);
            when(dice.nextInt(3)).thenReturn(2);
            click(leader, Chamber.EAST, "next_room");

            play.talk(member, Chamber.EAST.guardian);

            verify(member).teleToLocation(Chamber.EAST.rooms.get(3), run, 0);
        }

        @Test
        void place_shouldBeStoredUnderTheNameItHasAlways() {
            standsAt(member, new Location(100, 200, 300));
            enter(Chamber.EAST);

            final List<Long> actual = WorldLoopExtension.callInPass(() -> Stream.of("returnX", "returnY", "returnZ")
                    .map(name ->
                            CharacterValue.named("ChambersOfDelusion", name).of(member))
                    .toList());

            assertThat(actual).containsExactly(100L, 200L, 300L);
        }
    }

    @Nested
    class ChangeByTime {
        @ParameterizedTest(name = "drawn {0}: after {1} s")
        @CsvSource({"0, 480", "119, 599"})
        void room_shouldChange_8To10MinutesAfterTheEntry(int drawn, int seconds) {
            when(dice.nextInt(120)).thenReturn(drawn);
            when(dice.nextInt(1_000)).thenReturn(999);
            enter(Chamber.EAST);
            standsAt(member, new Location(1, 2, 3));

            pass(Duration.ofSeconds(seconds).minus(QUAKE).minus(A_MOMENT));
            assertThat(quakesOf(member)).isEmpty();
            pass(A_MOMENT);
            assertThat(quakesOf(member))
                    .containsExactly(EarthquakeFelt.builder()
                            .x(1)
                            .y(2)
                            .z(3)
                            .intensity(20)
                            .duration(Duration.ofSeconds(10))
                            .build());
            assertThat(quakesOf(leader)).hasSize(1);

            pass(QUAKE.minus(A_MOMENT));
            verifyNoInteractions(movements);
            pass(A_MOMENT);

            verify(movements).teleportNear(eq(leader), any());
            isLedTo(member, Chamber.EAST, 0);
        }

        @Test
        void who_shouldBeLeftAlone_whenOutsideOrInAnotherParty() {
            final int run = enter(Chamber.EAST);
            final Player stranger = stage.player("Selina");
            stage.party(stranger);
            stage.put(stranger, run);
            stage.put(member, 0);

            waitForTheChange();

            verify(movements).teleportNear(eq(leader), any());
            for (Player other : List.of(member, stranger)) {
                isNotLed(other);
                assertThat(quakesOf(other)).isEmpty();
            }
        }

        @ParameterizedTest(name = "{0}: room {1}")
        @CsvSource({"324, 4", "325, 0"})
        void smallChamber_shouldLeadToTheRaid_325TimesOfAThousand(int drawn, int room) {
            enter(Chamber.EAST);
            when(dice.nextInt(1_000)).thenReturn(drawn);

            waitForTheChange();

            isLedTo(leader, Chamber.EAST, room);
        }

        @Test
        void smallChamber_shouldLeadAwayFromTheRaid_intoEachOfTheOtherRooms() {
            stage.endIn(instanceOf(enter(Chamber.EAST)), Duration.ofHours(5));
            for (int room : List.of(0, 1, 2, 3)) {
                waitForTheChange();
                isLedTo(leader, Chamber.EAST, 4);
                when(dice.nextInt(4)).thenReturn(room);

                waitForTheChange();

                isLedTo(leader, Chamber.EAST, room);
            }
        }

        @ParameterizedTest(name = "{0} ms longer than the wait: {1}")
        @CsvSource({"0, 0", "1, 1"})
        void room_shouldChangeAgain_whenTheRunLastsLongerThanTheWait(int longer, int changes) {
            final int run = enter(Chamber.EAST);
            stage.endIn(instanceOf(run), SHORTEST_WAIT.multipliedBy(2).plusMillis(longer));
            waitForTheChange();
            isLedTo(leader, Chamber.EAST, 4);

            waitForTheChange();

            verify(movements, times(changes)).teleportNear(eq(leader), any());
            assertThat(quakesOf(leader)).hasSize(1 + changes);
        }

        @Test
        void greatChamber_shouldLeadToTheRaid_onlyWithLessThan10MinutesLeft() {
            final int run = enter(Chamber.SQUARE);
            final Duration tenMinutes = Duration.ofMinutes(10);
            stage.endIn(instanceOf(run), SHORTEST_WAIT.plus(tenMinutes));
            waitForTheChange();
            isLedTo(leader, Chamber.SQUARE, 0);
            verifyNoInteractions(speech);

            stage.endIn(instanceOf(run), SHORTEST_WAIT.plus(tenMinutes).minus(A_MOMENT));
            waitForTheChange();

            isLedTo(leader, Chamber.SQUARE, 8);
            verify(instanceOf(run))
                    .setDuration((int) Duration.ofMinutes(30).minus(A_MOMENT).toMillis());
            verify(speech)
                    .say(
                            inside(run, 32_692),
                            NpcStringId.TWENTY_MINUTES_ARE_ADDED_TO_THE_REMAINING_TIME_IN_THE_INSTANT_ZONE);
        }

        @Test
        void greatChamber_shouldStayBeforeTheRaid_andLeaveTheMark() {
            final int run = enter(Chamber.TOWER);
            stage.endIn(instanceOf(run), Duration.ofMinutes(9));
            waitForTheChange();
            isLedTo(leader, Chamber.TOWER, 8);
            holdsAMark(leader);

            click(leader, Chamber.TOWER, "next_room");
            waitForTheChange();

            verifyNoInteractions(movements);
            assertThat(play.pagesOf(leader)).containsExactly("no_room.html");
            verify(items).takeAll(leader, MARK);
            verify(instanceOf(run)).setDuration(anyInt());
        }
    }

    @Nested
    class Managers {
        @ParameterizedTest
        @EnumSource
        void mark_shouldLeadToAnyOtherRoomButThatOfTheRaid_askedOfAnyManager(Chamber chamber) {
            final int run = enter(chamber);
            holdsAMark(leader);
            final int others = chamber.raidRoom() - 1;
            int present = 1;
            for (int managerId : chamber.managers()) {
                for (int drawn = 0; drawn < others; drawn++) {
                    when(dice.nextInt(others)).thenReturn(drawn);

                    play.click(leader, inside(run, managerId), "next_room");

                    present = drawn < present ? drawn : drawn + 1;
                    verify(movements).teleportNear(eq(member), any());
                    isLedTo(leader, chamber, present);
                }
            }
        }

        /** And leaves alone who has left the chamber before their turn. */
        @ParameterizedTest
        @ValueSource(strings = {"next_room", "go_out"})
        void manager_shouldMoveTheParty_oneByOne(String link) {
            List.of(leader, member).forEach(player -> standsAt(player, new Location(100, 200, 300)));
            enter(Chamber.EAST);
            holdsAMark(leader);

            try (BusyMassWork crowd = new BusyMassWork()) {
                click(leader, Chamber.EAST, link);
                verifyNoInteractions(movements);
                stage.put(member, 0);
                crowd.end();
            }

            verify(movements).teleportNear(eq(leader), any());
            isNotLed(member);
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "next_room, member without a party, no_party.html",
            "next_room, member, no_leader.html",
            "next_room, leader without a mark, no_item.html",
            "next_room, member with a party of their own, no_leader.html",
            "go_out, member without a party, no_party.html",
            "go_out, member, no_leader.html",
            "go_out, member with a party of their own, no_leader.html"
        })
        void manager_shouldRefuse(String link, String who, String page) {
            enter(Chamber.EAST);
            holdsAMark(member);
            final Player asking = who.startsWith("leader") ? leader : member;
            if (who.endsWith("without a party")) {
                when(asking.getParty()).thenReturn(null);
            } else if (who.endsWith("of their own")) {
                stage.party(asking);
            }

            click(asking, Chamber.EAST, link);

            assertThat(play.pagesOf(asking)).containsExactly(page);
            verifyNoInteractions(movements);
            verify(items).takeAll(asking, MARK);
        }

        @Test
        void mark_shouldGo_andBeginTheWaitAnew_neverForTheRaid() {
            enter(Chamber.EAST);
            holdsAMark(leader);
            pass(SHORTEST_WAIT.minus(QUAKE));

            click(leader, Chamber.EAST, "next_room");

            isLedTo(leader, Chamber.EAST, 0);
            verify(items, times(2)).takeAll(leader, MARK);
            verify(dice, never()).nextInt(1_000);
            pass(SHORTEST_WAIT.minus(QUAKE).minus(A_MOMENT));
            verifyNoInteractions(movements);
            assertThat(quakesOf(leader)).hasSize(1);
            pass(A_MOMENT);
            assertThat(quakesOf(leader)).hasSize(2);
        }

        @Test
        void leader_shouldLeadOutWhoIsInside_backToWhereTheyCameFrom() {
            final Location hall = new Location(-114_597, -152_501, -6_750);
            final Player elsewhere = stage.player("Selina");
            party = stage.party(leader, member, elsewhere);
            List.of(leader, member, elsewhere).forEach(player -> standsAt(player, hall));
            final int run = enter(Chamber.EAST);
            stage.put(elsewhere, 0);
            standsAt(leader, Chamber.EAST.rooms.get(1));

            click(leader, Chamber.EAST, "go_out");

            for (Player leaving : List.of(leader, member)) {
                verify(movements).teleportNear(leaving, hall);
                assertThat(belongsTo(run, leaving)).isFalse();
            }
            isNotLed(elsewhere);
            assertThat(belongsTo(run, elsewhere)).isTrue();
            verify(instanceOf(run)).setEmptyDestroyTime(0);
        }

        @Test
        void leader_shouldLeadOutEverybodyInside_ofWhateverParty() {
            final Player third = stage.player("Selina");
            party = stage.party(leader, member, third);
            final int run = enter(Chamber.EAST);
            when(member.getParty()).thenReturn(null);
            stage.party(third);

            click(leader, Chamber.EAST, "go_out");

            for (Player leaving : List.of(leader, member, third)) {
                verify(instanceOf(run)).eject(leaving);
                assertThat(belongsTo(run, leaving)).isFalse();
            }
        }

        /** One logs out before their turn, and one comes back through the guardian. */
        @Test
        void chamber_shouldEnd_onceEverybodyHasHadTheirTurnToGoOut() {
            final Player returning = stage.player("Selina");
            party = stage.party(leader, member, returning);
            final int run = enter(Chamber.EAST);
            stage.put(returning, 0);

            try (BusyMassWork crowd = new BusyMassWork()) {
                click(leader, Chamber.EAST, "go_out");
                when(member.isOnline()).thenReturn(false);
                stage.put(returning, run);
                verify(instanceOf(run), never()).setDuration(anyInt());
                crowd.end();
            }
            final InOrder order = inOrder(instanceOf(run));
            order.verify(instanceOf(run)).eject(leader);
            order.verify(instanceOf(run)).setDuration(0);

            waitForTheChange();

            verify(instanceOf(run)).eject(any());
            verifyNoInteractions(movements);
            assertThat(quakesOf(returning)).isEmpty();
        }

        @Test
        void chamber_shouldTakeNoOrder_onceItIsOver() {
            final int run = enter(Chamber.SQUARE);
            stage.put(member, 0);
            click(leader, Chamber.SQUARE, "go_out");
            stage.put(member, run);
            when(party.getLeader()).thenReturn(member);
            when(party.isLeader(member)).thenReturn(true);
            holdsAMark(member);

            click(member, Chamber.SQUARE, "next_room");

            assertThat(play.pagesOf(member)).containsExactly("no_leader.html");
            verifyNoInteractions(movements);
            verify(instanceOf(run)).setDuration(anyInt());
        }

        /** Whose stored place is 0, 0. */
        @Test
        void who_shouldBePutOutByTheReflection_withoutAPlaceToGoBackTo() {
            final int run = enter(Chamber.EAST);

            click(leader, Chamber.EAST, "go_out");

            for (Player leaving : List.of(leader, member)) {
                verify(instanceOf(run)).eject(leaving);
                assertThat(belongsTo(run, leaving)).isFalse();
            }
            verifyNoInteractions(movements);
        }

        @Test
        void member_shouldFindTheParty_exactlyInItsRoom() {
            enter(Chamber.EAST);

            click(member, Chamber.EAST, "look_party");

            verify(movements).teleport(member, Chamber.EAST.rooms.get(1));
        }

        @ParameterizedTest(name = "in another party: {0}")
        @ValueSource(booleans = {true, false})
        void stranger_shouldNotFindTheParty(boolean inAnotherParty) {
            final int run = enter(Chamber.EAST);
            final Player stranger = stage.player("Selina");
            stage.put(stranger, run);
            if (inAnotherParty) {
                stage.party(stranger);
            }

            click(stranger, Chamber.EAST, "look_party");

            verifyNoInteractions(movements);
        }

        @Test
        void run_shouldGoOn_besideAnother() {
            enter(Chamber.EAST);
            final Player other = stage.player("Selina");
            stage.party(other);
            holdsAMark(other);
            assertThat(enter(other, Chamber.EAST)).isNotEqualTo(leader.getInstanceId());

            click(other, Chamber.EAST, "next_room");

            isNotLed(leader);
            isLedTo(other, Chamber.EAST, 0);
            click(member, Chamber.EAST, "look_party");
            verify(movements).teleport(member, Chamber.EAST.rooms.get(1));
        }
    }

    @Nested
    class Watch {
        @Test
        void who_shouldBeLedOutEveryMinute_whenNotOfTheParty() {
            final int run = enter(Chamber.EAST);
            final Player stranger = stage.player("Selina");
            stage.put(stranger, run);

            pass(A_MINUTE.minus(A_MOMENT));
            verify(instanceOf(run), never()).eject(any());
            pass(A_MOMENT);

            verify(instanceOf(run)).eject(stranger);
            when(member.getParty()).thenReturn(null);
            pass(A_MINUTE);

            verify(instanceOf(run)).eject(member);
            assertThat(belongsTo(run, member)).isFalse();
            verify(instanceOf(run), never()).eject(leader);
        }

        @Test
        void strangers_shouldBeLedOut_oneByOne() {
            final int run = enter(Chamber.EAST);
            final Player staying = stage.player("Selina");
            final Player leaving = stage.player("Darin");
            List.of(staying, leaving).forEach(stranger -> stage.put(stranger, run));
            pass(A_MINUTE.minus(A_MOMENT));

            try (BusyMassWork crowd = new BusyMassWork()) {
                pass(A_MOMENT);
                verify(instanceOf(run), never()).eject(any());
                stage.put(leaving, 0);
                crowd.end();
            }

            verify(instanceOf(run)).eject(staying);
            verify(instanceOf(run), never()).eject(leaving);
        }

        @ParameterizedTest(name = "{0} ms left: {1}")
        @CsvSource({"60000, 1", "59999, 0"})
        void watch_shouldEnd_withTheLastMinute(int left, int each) {
            final int run = enter(Chamber.EAST);
            when(member.getParty()).thenReturn(null);
            stage.endIn(instanceOf(run), A_MINUTE.plusMillis(left));

            pass(A_MINUTE);
            verify(instanceOf(run), times(each)).eject(member);
            stage.endIn(instanceOf(run), Duration.ofMinutes(10));
            pass(A_MINUTE);

            verify(instanceOf(run), times(2 * each)).eject(member);
        }
    }

    @Nested
    class TheRaid {
        @ParameterizedTest
        @EnumSource
        void aenkinel_shouldTakeTheRunOfTheDay_withHisDeath(Chamber chamber) {
            final Attackable aenkinel = inside(enter(chamber), chamber.aenkinel);

            stage.dieUntold(aenkinel);

            locks.verify(() -> Reentries.lockRunOf(aenkinel));
            assertThat(stage.calledGroups()).containsExactly("monsters");
        }

        @Test
        void smallChamber_shouldBringTheChests_andChangeTheRoomAMinuteLater() {
            final int run = enter(Chamber.WEST);
            pass(SHORTEST_WAIT.minus(QUAKE).minus(A_MOMENT));

            stage.kill(leader, inside(run, Chamber.WEST.aenkinel));

            assertThat(stage.calledGroups()).containsExactly("monsters", "boxes");
            pass(A_MINUTE.minus(QUAKE).minus(A_MOMENT));
            assertThat(quakesOf(leader)).isEmpty();
            pass(A_MOMENT);
            assertThat(quakesOf(leader)).hasSize(1);
            verifyNoInteractions(movements);
            pass(QUAKE);
            isLedTo(leader, Chamber.WEST, 4);
            verify(instanceOf(run), never()).setDuration(anyInt());
        }

        @ParameterizedTest(name = "{0} ms left: {1}")
        @CsvSource({"300001, 1", "300000, 0"})
        void greatChamber_shouldEndIn5Minutes_unlessItEndsBefore(int left, int shortened) {
            final int run = enter(Chamber.TOWER);
            stage.endIn(instanceOf(run), Duration.ofMillis(left));

            stage.kill(leader, inside(run, Chamber.TOWER.aenkinel));

            verify(instanceOf(run), times(shortened)).setDuration(300_000);
            assertThat(stage.calledGroups()).containsExactly("monsters", "boxes");
        }
    }

    @Nested
    class Chests {
        private static final int CHEST = 18_838;
        private static final SkillHolder LUCKY = new SkillHolder(5_758, 1);
        private static final SkillHolder EXPLOSION = new SkillHolder(5_376, 4);

        private Attackable chest(int npcId, double leaves) {
            final Attackable chest = play.npc(npcId);
            when(chest.getMaxHp()).thenReturn(1_009);
            when(chest.getCurrentHp()).thenReturn(leaves);
            return chest;
        }

        /** @param each what is drawn for each of its items */
        private Attackable struck(int luck, int each) {
            when(dice.nextInt(100)).thenReturn(luck, each);
            final Attackable chest = chest(CHEST, 1);
            play.attack(leader, chest, false);
            return chest;
        }

        private ScriptEvent told(Npc chest) {
            final ArgumentCaptor<ScriptEvent> told = ArgumentCaptor.forClass(ScriptEvent.class);
            verify(events).send(eq(chest), eq(2_000), told.capture());
            return told.getValue();
        }

        private List<String> dropped() {
            final ArgumentCaptor<Integer> itemIds = ArgumentCaptor.forClass(Integer.class);
            final ArgumentCaptor<Long> counts = ArgumentCaptor.forClass(Long.class);
            verify(drops, atLeast(0)).drop(any(), eq(leader), itemIds.capture(), counts.capture());
            return IntStream.range(0, itemIds.getAllValues().size())
                    .mapToObj(row -> counts.getAllValues().get(row) + "x"
                            + itemIds.getAllValues().get(row))
                    .toList();
        }

        @ParameterizedTest(name = "{0} with {1} left: {2}")
        @CsvSource({"18838, 100, 0", "18838, 99.9, 1", "18820, 99.9, 1", "18823, 0, 1"})
        void chest_shouldOpenOnce_whenABlowLeavesLessThanATenth(int npcId, double leaves, int opened) {
            final Attackable chest = chest(npcId, leaves);

            play.attack(leader, chest, false);
            play.attack(leader, chest, false);

            verify(events, times(opened)).send(eq(chest), anyInt(), any());
            verify(casting, times(opened)).cast(chest, LUCKY);
        }

        @ParameterizedTest(name = "{0} drawn for each")
        @CsvSource(
                nullValues = "nothing",
                value = {
                    "15, 3x4042 4x4044 4x4043 2x9628",
                    "16, 3x4042 4x4044 4x4043",
                    "32, 3x4042 4x4044 4x4043",
                    "33, 4x4044 4x4043",
                    "49, 4x4044 4x4043",
                    "50, nothing"
                })
        void luckyChest_shouldDropEachItemByItsOwnChance(int each, String expected) {
            struck(24, each);

            assertThat(dropped()).isEqualTo(expected == null ? List.of() : List.of(expected.split(" ")));
        }

        @Test
        void otherChest_shouldExplode_withThoseAround() {
            final Attackable chest = struck(25, 0);

            assertThat(dropped()).isEmpty();
            verify(casting).cast(chest, EXPLOSION);
            final Attackable listener = play.npc(CHEST);
            play.hear(listener, chest, told(chest));
            verify(casting).cast(listener, EXPLOSION);
        }

        @ParameterizedTest(name = "drawn {0}")
        @ValueSource(ints = {0, 25})
        void chests_shouldGo_whoeverStandsNear(int drawn) {
            final Attackable struck = struck(drawn, 50);
            final Attackable listener = play.npc(CHEST);

            play.hear(listener, struck, told(struck));

            final InOrder order = inOrder(casting, death);
            for (Attackable chest : List.of(struck, listener)) {
                order.verify(casting).cast(chest, drawn == 0 ? LUCKY : EXPLOSION);
                order.verify(death).kill(chest, null);
            }
        }

        @Test
        void chest_shouldOpenWithALuckyOne_andNotAgain() {
            final Attackable lucky = struck(0, 50);
            final Attackable listener = chest(Chamber.SQUARE.chest, 1);

            play.hear(listener, lucky, told(lucky));
            play.attack(leader, listener, false);

            verify(casting).cast(listener, LUCKY);
            verify(events, never()).send(eq(listener), anyInt(), any());
        }
    }

    @Nested
    class Pages {
        private static final int FIRST_MANAGER = 32_664;
        private static final Pattern LINK = Pattern.compile("bypass -h Script ([^\"]+)\"");

        static IntStream guardiansAndManagers() {
            return IntStream.rangeClosed(32_658, 32_701);
        }

        @ParameterizedTest
        @MethodSource("guardiansAndManagers")
        void page_shouldLeadToTheScript(int npcId) throws IOException {
            final String page = Files.readString(Path.of("data/html/default/" + npcId + ".htm"));

            final List<String> actual =
                    LINK.matcher(page).results().map(link -> link.group(1)).toList();

            assertThat(actual)
                    .isEqualTo(
                            npcId < FIRST_MANAGER
                                    ? List.of("ChambersOfDelusion", "DelusionTeleport")
                                    : List.of(
                                            "ChambersOfDelusion next_room",
                                            "ChambersOfDelusion go_out",
                                            "ChambersOfDelusion look_party"));
        }
    }
}
