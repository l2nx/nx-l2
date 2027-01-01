/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CavernOfThePirateCaptain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionSettings;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CavernOfThePirateCaptainTest {
    private static final int PATHFINDER = 32713;
    private static final int CANDLE = 32705;
    private static final int ZAKEN_BY_DAY = 29176;
    private static final int ZAKEN_FOR_THE_STRONG = 29181;
    private static final int VEIL_MASTER = 29024;

    private static final String BY_DAY = "enter60";
    private static final String BY_NIGHT = "enter60night";
    private static final String FOR_THE_STRONG = "enter83";

    private static final int FLAME = 15280;
    private static final int RED = 15281;
    private static final int BLUE = 15302;

    private static final int RING = 15763;

    private static final Duration LINE_STAYS = Duration.ofSeconds(6);
    private static final int OPEN_WORLD = 0;

    // @formatter:off
    private static final int[][] CANDLES_BEFORE = {
        {53313, 220133, -3498}, {53313, 218079, -3498}, {54240, 221045, -3498}, {54325, 219095, -3498},
        {54240, 217155, -3498}, {55257, 220028, -3498}, {55257, 218172, -3498}, {56280, 221045, -3498},
        {56195, 219095, -3498}, {56280, 217155, -3498}, {57215, 220133, -3498}, {57215, 218079, -3498},
        {53313, 220133, -3226}, {53313, 218079, -3226}, {54240, 221045, -3226}, {54325, 219095, -3226},
        {54240, 217155, -3226}, {55257, 220028, -3226}, {55257, 218172, -3226}, {56280, 221045, -3226},
        {56195, 219095, -3226}, {56280, 217155, -3226}, {57215, 220133, -3226}, {57215, 218079, -3226},
        {53313, 220133, -2954}, {53313, 218079, -2954}, {54240, 221045, -2954}, {54325, 219095, -2954},
        {54240, 217155, -2954}, {55257, 220028, -2954}, {55257, 218172, -2954}, {56280, 221045, -2954},
        {56195, 219095, -2954}, {56280, 217155, -2954}, {57215, 220133, -2954}, {57215, 218079, -2954},
    };

    /** Each room's middle, then its four candles by number from 1; the first two call guards into it. */
    private static final int[][] ROOMS_BEFORE = {
        {54240, 220133, -3498, 1, 3, 4, 6},
        {54240, 218073, -3498, 2, 5, 4, 7},
        {55265, 219095, -3498, 4, 9, 6, 7},
        {56289, 220133, -3498, 8, 11, 6, 9},
        {56289, 218073, -3498, 10, 12, 7, 9},
        {54240, 220133, -3226, 13, 15, 16, 18},
        {54240, 218073, -3226, 14, 17, 16, 19},
        {55265, 219095, -3226, 21, 16, 19, 18},
        {56289, 220133, -3226, 20, 23, 21, 18},
        {56289, 218073, -3226, 22, 24, 19, 21},
        {54240, 220133, -2954, 25, 27, 28, 30},
        {54240, 218073, -2954, 26, 29, 28, 31},
        {55265, 219095, -2954, 33, 28, 31, 30},
        {56289, 220133, -2954, 32, 35, 30, 33},
        {56289, 218073, -2954, 34, 36, 31, 33},
    };
    // @formatter:on

    private static final int ROOMS_OF_A_FLOOR = 5;
    private static final int CANDLES_OF_A_FLOOR = 12;
    private static final int[] ROOM_OF_ZAKEN = ROOMS_BEFORE[7];

    private final RandomGenerator dice = mock(RandomGenerator.class);
    private final Queue<Integer> draws = new ArrayDeque<>();
    private final ManualGameClock time = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final NpcAi ai = mock(NpcAi.class);
    private final Items items = mock(Items.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene screen = mock(Scene.class);
    private int roll;
    private FixedClockBinding clock;
    private ChangedSetting<ReflectionSettings> settings;
    private DungeonStage stage;
    private ScriptPlay play;
    private List<Player> raid;
    private Player leader;
    private Player fighter;

    @BeforeEach
    void setUp() {
        when(dice.nextInt(anyInt())).thenAnswer(call -> {
            if (call.<Integer>getArgument(0) == 100) {
                return roll;
            }
            return draws.isEmpty() ? 0 : draws.remove();
        });
        clock = FixedClockBinding.bind(time, () -> dice);
        settings = ChangedSetting.of(GameSettings.REFLECTION, "closes-after=7m");
        when(scenes.forPlayers(any())).thenReturn(screen);
        stage = new DungeonStage();
        play = stage.play(new CavernOfThePirateCaptain(
                new Reflections(), new Parties(), ScriptPlay.timers(), stage.spawns(), ai, scenes, items));
        raid = IntStream.rangeClosed(1, 9)
                .mapToObj(number -> stage.player("Raider" + number))
                .toList();
        leader = raid.get(0);
        fighter = raid.get(1);
    }

    @AfterEach
    void tearDown() {
        stage.close();
        settings.close();
        clock.close();
    }

    private void gather() {
        stage.party(leader, raid.subList(1, raid.size()).toArray(Player[]::new));
    }

    private void ask(String link) {
        play.click(leader, PATHFINDER, link);
    }

    private void enter(String link, int row) {
        draws.addAll(Collections.nCopies(raid.size(), 0));
        draws.addAll(List.of(row / ROOMS_OF_A_FLOOR, row % ROOMS_OF_A_FLOOR));
        gather();
        ask(link);
        when(stage.dungeon().getInstanceStartTime()).thenReturn(time.gameMillis());
    }

    private void enter(String link) {
        enter(link, 7);
    }

    private int run() {
        return stage.dungeon().getId();
    }

    private Attackable candle(int number) {
        return stage.npcs(CANDLE).toList().get(number - 1);
    }

    private Attackable red() {
        return candle(1);
    }

    private void light(int number) {
        play.firstTalk(fighter, candle(number));
    }

    private Attackable lightBlue(int count) {
        for (int i = 0; i < count; i++) {
            light(ROOM_OF_ZAKEN[3 + i]);
        }
        return candle(ROOM_OF_ZAKEN[2 + count]);
    }

    private static Location place(int[] row) {
        return new Location(row[0], row[1], row[2]);
    }

    private static Location beside(int[] row, int x, int y) {
        return new Location(row[0] + x, row[1] + y, row[2]);
    }

    private List<Location> placesOf(int npcId) {
        final int run = run();
        final ArgumentCaptor<Location> places = ArgumentCaptor.captor();
        verify(stage.spawns(), atLeast(0)).spawn(eq(npcId), places.capture(), eq(run));
        return places.getAllValues();
    }

    private List<Integer> idsOfTheGuards() {
        return stage.idsOfAll().stream().skip(CANDLES_BEFORE.length + 1L).toList();
    }

    private static MessageShown naming(MessageKey reason, Player member) {
        return MessageShown.builder(reason)
                .player(member.getAppearance().getVisibleName())
                .build();
    }

    static IntStream rowsOfTheRooms() {
        return IntStream.range(0, ROOMS_BEFORE.length);
    }

    @Nested
    class Entry {
        @ParameterizedTest(name = "{0}")
        @CsvSource({"enter60, 133, 29176", "enter60night, 114, 29022", "enter83, 135, 29181"})
        void link_shouldLeadToItsOwnZaken_hiddenAndIdle(String link, int template, int zakenId) {
            when(leader.isGM()).thenReturn(true);

            enter(link);

            assertThat(stage.templatesOfTheRuns()).containsExactly(template);
            assertThat(placesOf(zakenId)).containsExactly(place(ROOM_OF_ZAKEN));
            verify(scenes).hide(stage.last(zakenId));
            verify(ai).pause(stage.last(zakenId));
            assertThat(idsOfTheGuards()).isEmpty();
        }

        @ParameterizedTest(name = "{0} with {1} players: {2}")
        @CsvSource({
            "enter60, 8, false",
            "enter60, 9, true",
            "enter60, 27, true",
            "enter60, 28, false",
            "enter60night, 71, false",
            "enter60night, 72, true",
            "enter60night, 450, true",
            "enter60night, 451, false",
            "enter83, 8, false",
            "enter83, 9, true",
            "enter83, 27, true",
            "enter83, 28, false"
        })
        void raid_shouldEnter_onlyInTheRightNumber(String link, int players, boolean expected) {
            final CommandChannel channel = mock(CommandChannel.class);
            when(channel.isLeader(leader)).thenReturn(true);
            doAnswer(call -> {
                        final List<Player> members = call.getArgument(0);
                        members.add(leader);
                        return members.addAll(Collections.nCopies(players - 1, fighter));
                    })
                    .when(channel)
                    .collectMembers(any());
            final Party party = stage.party(leader, fighter);
            when(party.isInCommandChannel()).thenReturn(true);
            when(party.getCommandChannel()).thenReturn(channel);

            ask(link);

            if (expected) {
                assertThat(stage.templatesOfTheRuns()).hasSize(1);
            } else {
                assertThat(stage.templatesOfTheRuns()).isEmpty();
                verify(leader).tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
            }
        }

        @Test
        void raid_shouldBeRefused_withoutAPartyOrItsLeader() {
            ask(BY_DAY);
            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);

            stage.party(leader, fighter);
            play.click(fighter, PATHFINDER, BY_DAY);
            verify(fighter).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);

            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @Test
        void gameMaster_shouldEnterAlone() {
            when(leader.isGM()).thenReturn(true);

            ask(BY_NIGHT);

            assertThat(stage.templatesOfTheRuns()).hasSize(1);
        }

        @ParameterizedTest(name = "{0} from level {1}")
        @CsvSource({"enter60, 55", "enter60night, 55", "enter83, 78"})
        void raid_shouldEnter_onlyWithEveryMemberAtTheLevel(String link, int least) {
            when(leader.isGM()).thenReturn(true);
            gather();
            when(fighter.getLevel()).thenReturn(least - 1);
            ask(link);
            verify(leader)
                    .tell(naming(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY, fighter));
            assertThat(stage.templatesOfTheRuns()).isEmpty();

            when(fighter.getLevel()).thenReturn(least);
            ask(link);

            assertThat(stage.templatesOfTheRuns()).hasSize(1);
        }

        @Test
        void raid_shouldEnter_onlyWithEveryMemberNearTheLeader() {
            gather();
            when(fighter.getX()).thenReturn(1_001);
            ask(BY_DAY);
            verify(leader)
                    .tell(naming(
                            MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED,
                            fighter));
            assertThat(stage.templatesOfTheRuns()).isEmpty();

            when(fighter.getX()).thenReturn(1_000);
            ask(BY_DAY);

            assertThat(stage.templatesOfTheRuns()).hasSize(1);
        }

        @Test
        void eachMember_shouldArriveAtAnEntranceOfTheirOwn_alsoOnTheWayBack() {
            gather();
            draws.addAll(List.of(0, 1, 2));
            ask(BY_DAY);

            verify(leader).teleToLocation(new Location(52684, 219989, -3496), run(), 0);
            verify(fighter).teleToLocation(new Location(52669, 219120, -3224), run(), 0);
            verify(raid.get(2)).teleToLocation(new Location(52672, 219439, -3312), run(), 0);

            stage.put(fighter, OPEN_WORLD);
            when(fighter.getParty()).thenReturn(null);
            draws.clear();
            draws.add(2);
            play.click(fighter, PATHFINDER, BY_DAY);

            verify(fighter).teleToLocation(new Location(52672, 219439, -3312), run(), 0);
            assertThat(stage.templatesOfTheRuns()).hasSize(1);
            assertThat(stage.idsOfAll()).as("candles and Zaken").hasSize(CANDLES_BEFORE.length + 1);
        }
    }

    @Nested
    class House {
        @Test
        void candles_shouldStandWhereTheyStoodBefore() {
            enter(BY_DAY);

            assertThat(placesOf(CANDLE))
                    .containsExactly(Arrays.stream(CANDLES_BEFORE)
                            .map(CavernOfThePirateCaptainTest::place)
                            .toArray(Location[]::new));
        }

        @ParameterizedTest(name = "Zaken in the room {0}")
        @MethodSource(
                "app.l2nx.highfive.scripts.instances.CavernOfThePirateCaptain.CavernOfThePirateCaptainTest#rowsOfTheRooms")
        void candles_shouldLeadToZakenOrCallGuardsIntoTheirRoom_asBefore(int row) {
            enter(BY_DAY, row);
            assertThat(placesOf(ZAKEN_BY_DAY)).containsExactly(place(ROOMS_BEFORE[row]));

            final List<Integer> blue = new ArrayList<>();
            for (int number = 1; number <= CANDLES_BEFORE.length; number++) {
                final int calls = placesOf(VEIL_MASTER).size();
                light(number);
                play.pass(Duration.ofMillis(3_500));

                final List<Location> called = placesOf(VEIL_MASTER);
                if (called.size() == calls) {
                    blue.add(number);
                } else {
                    assertThat(called.getLast()).as("candle %d", number).isEqualTo(place(roomBefore(number)));
                }
            }

            assertThat(blue)
                    .containsExactlyInAnyOrder(
                            Arrays.stream(ROOMS_BEFORE[row], 3, 7).boxed().toArray(Integer[]::new));
        }

        private static int[] roomBefore(int candle) {
            return Arrays.stream(ROOMS_BEFORE)
                    .filter(room -> (room[3] == candle) || (room[4] == candle))
                    .findFirst()
                    .orElseGet(() -> ROOMS_BEFORE[((candle - 1) / CANDLES_OF_A_FLOOR * ROOMS_OF_A_FLOOR) + 2]);
        }
    }

    @Nested
    class Candles {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "enter60, 29023 29024 29027 29026",
            "enter60night, 29023 29024 29027 29026",
            "enter83, 29182 29183 29185 29184"
        })
        void redCandle_shouldBurnAndThenCallGuards(String link, String guards) {
            when(leader.isGM()).thenReturn(true);
            enter(link);
            stage.put(leader, OPEN_WORLD);
            final Npc candle = red();
            when(candle.calculateDistance3D(fighter)).thenReturn(300.0);
            draws.addAll(List.of(349, 0, 0, 349, 1, 2, 3, 4));

            light(1);
            play.pass(Duration.ofMillis(499));
            verify(scenes, never()).arm(any(), anyInt());
            play.pass(Duration.ofMillis(1));
            verify(scenes).arm(red(), FLAME);
            play.pass(Duration.ofMillis(2_999));
            verify(scenes, never()).arm(red(), RED);
            assertThat(idsOfTheGuards()).isEmpty();
            play.pass(Duration.ofMillis(1));

            verify(scenes).arm(red(), RED);
            verify(scenes).forPlayers(raid.subList(1, raid.size()));
            verify(screen).screenLine(NpcStringId.THE_CANDLES_CAN_LEAD_YOU_TO_ZAKEN_DESTROY_HIM, LINE_STAYS);
            final List<Integer> expected =
                    Arrays.stream(guards.split(" ")).map(Integer::valueOf).toList();
            assertThat(idsOfTheGuards()).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(expected.stream().flatMap(id -> placesOf(id).stream()))
                    .containsExactlyInAnyOrder(
                            beside(ROOMS_BEFORE[0], 349, 0),
                            beside(ROOMS_BEFORE[0], 0, 349),
                            beside(ROOMS_BEFORE[0], 1, 2),
                            beside(ROOMS_BEFORE[0], 3, 4));
            verify(dice, times(8)).nextInt(350);
            expected.forEach(id -> verify(ai).attack(stage.last(id), fighter));
        }

        @Test
        void redCandle_shouldCallGuardsUponTheNearestRaider_whenWhoeverHasLitItIsGone() {
            enter(BY_DAY);
            final Player nearest = standNearest(red());
            light(1);
            leaveTheGame(fighter);

            play.pass(Duration.ofMillis(2_500));

            verify(scenes).arm(red(), RED);
            assertThat(idsOfTheGuards()).hasSize(4).allSatisfy(id -> verify(ai).attack(stage.last(id), nearest));
        }

        @Test
        void redCandle_shouldCallGuardsUponTheNearestRaider_whenAVisitorHasLitIt() {
            enter(BY_DAY);
            final Player nearest = standNearest(red());
            final Player visitor = stage.player("Visitor");
            stage.put(visitor, run());

            play.firstTalk(visitor, red());
            play.pass(Duration.ofMillis(3_500));

            assertThat(idsOfTheGuards()).hasSize(4).allSatisfy(id -> verify(ai).attack(stage.last(id), nearest));
        }

        @Test
        void redCandle_shouldCallGuardsUponNobody_whenNobodyIsInside() {
            enter(BY_DAY);
            light(1);
            raid.forEach(player -> stage.put(player, OPEN_WORLD));

            play.pass(Duration.ofMillis(3_500));

            assertThat(idsOfTheGuards())
                    .hasSize(4)
                    .allSatisfy(id -> assertThat(placesOf(id)).containsExactly(place(ROOMS_BEFORE[0])));
            verify(ai, never()).attack(any(), any());
        }

        @Test
        void blueCandle_shouldShowItsColour_whenWhoeverHasLitItIsGone() {
            enter(BY_DAY);
            final Npc blue = lightBlue(1);
            leaveTheGame(fighter);

            play.pass(Duration.ofMillis(2_500));

            verify(scenes).arm(blue, BLUE);
        }

        private Player standNearest(Npc candle) {
            final Player nearest = raid.get(4);
            raid.forEach(player -> when(candle.calculateDistance3D(player)).thenReturn(300.0));
            when(candle.calculateDistance3D(nearest)).thenReturn(200.0);
            return nearest;
        }

        private void leaveTheGame(Player player) {
            play.pass(Duration.ofSeconds(1));
            stage.logOut(player);
            WorldLoopExtension.runInPass(() -> Lives.end(player));
        }

        @Test
        void blueCandle_shouldBurnBlue_andCallNobody() {
            enter(BY_DAY);

            final Npc blue = lightBlue(1);
            play.pass(Duration.ofMillis(500));
            verify(scenes).arm(blue, FLAME);
            play.pass(Duration.ofMillis(2_999));
            verify(scenes, never()).arm(blue, BLUE);
            play.pass(Duration.ofMillis(1));

            verify(scenes).arm(blue, BLUE);
            assertThat(idsOfTheGuards()).isEmpty();
            verifyNoInteractions(screen);
        }

        @Test
        void candle_shouldBeLitOnce() {
            enter(BY_DAY);

            light(1);
            light(1);
            play.pass(Duration.ofSeconds(10));
            light(1);
            play.pass(Duration.ofSeconds(10));

            verify(scenes).arm(red(), FLAME);
            verify(scenes).arm(red(), RED);
            assertThat(idsOfTheGuards()).hasSize(4);
            assertThat(play.pagesOf(fighter)).isEmpty();
        }

        @Test
        void redCandle_shouldCallNobody_intoACavernThatCloses() {
            enter(BY_DAY);
            light(1);
            when(stage.dungeon().getNpc(anyInt())).thenReturn(null);

            play.pass(Duration.ofSeconds(4));

            assertThat(idsOfTheGuards()).isEmpty();
        }
    }

    @Nested
    class Zaken {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "enter60, 29176, 29023 29027 29026,",
            "enter60night, 29022, 29023 29027 29026,",
            "enter83, 29181, 29182 29185 29184, WHO_DARES_AWAKEN_THE_MIGHTY_ZAKEN"
        })
        void zaken_shouldShowHimselfWithThreeGuards_afterTheFourthBlueCandle(
                String link, int zakenId, String guards, NpcStringId line) {
            when(leader.isGM()).thenReturn(true);
            enter(link);
            final Player nearest = raid.get(4);
            final Player outside = raid.get(5);
            stage.put(outside, OPEN_WORLD);
            lightBlue(3);
            play.pass(Duration.ofSeconds(10));
            final Npc last = candle(ROOM_OF_ZAKEN[6]);
            raid.forEach(player -> when(last.calculateDistance3D(player)).thenReturn(300.0));
            when(last.calculateDistance3D(nearest)).thenReturn(200.0);
            when(last.calculateDistance3D(outside)).thenReturn(100.0);
            draws.addAll(List.of(349, 0, 0, 349, 1, 2));

            light(ROOM_OF_ZAKEN[6]);
            play.pass(Duration.ofMillis(5_499));
            verify(scenes, never()).show(any());
            assertThat(idsOfTheGuards()).isEmpty();
            play.pass(Duration.ofMillis(1));

            verify(scenes).show(stage.last(zakenId));
            verify(ai).resume(stage.last(zakenId));
            final List<Integer> expected =
                    Arrays.stream(guards.split(" ")).map(Integer::valueOf).toList();
            assertThat(idsOfTheGuards()).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(expected.stream().flatMap(id -> placesOf(id).stream()))
                    .containsExactlyInAnyOrder(
                            beside(ROOM_OF_ZAKEN, 349, 0), beside(ROOM_OF_ZAKEN, 0, 349), beside(ROOM_OF_ZAKEN, 1, 2));
            expected.forEach(id -> verify(ai).attack(stage.last(id), nearest));
            if (line != null) {
                verify(screen).screenLine(line, LINE_STAYS);
            }
            verifyNoMoreInteractions(screen);
        }

        @Test
        void zaken_shouldCome_whenWhoeverHasLitTheLastCandleIsGone() {
            enter(BY_DAY);
            lightBlue(4);
            stage.logOut(fighter);
            WorldLoopExtension.runInPass(() -> Lives.end(fighter));

            play.pass(Duration.ofMillis(5_500));

            verify(scenes).show(stage.last(ZAKEN_BY_DAY));
            assertThat(idsOfTheGuards()).hasSize(3);
        }

        @Test
        void guards_shouldStandInTheMiddle_whenNobodyIsInside() {
            enter(BY_DAY);
            lightBlue(4);
            raid.forEach(player -> stage.put(player, OPEN_WORLD));
            draws.addAll(List.of(7, 7, 7, 7, 7, 7));

            play.pass(Duration.ofMillis(5_500));

            verify(scenes).show(stage.last(ZAKEN_BY_DAY));
            assertThat(idsOfTheGuards())
                    .hasSize(3)
                    .allSatisfy(id -> assertThat(placesOf(id)).containsExactly(place(ROOM_OF_ZAKEN)));
            verify(ai, never()).attack(any(), any());
        }

        @Test
        void zaken_shouldNotCome_intoACavernThatCloses() {
            enter(BY_DAY);
            lightBlue(4);
            when(stage.dungeon().getNpc(anyInt())).thenReturn(null);

            play.pass(Duration.ofMillis(5_500));

            verify(scenes, never()).show(any());
            assertThat(idsOfTheGuards()).isEmpty();
        }
    }

    @Nested
    class End {
        @ParameterizedTest(name = "{0}")
        @CsvSource({"enter60, 29176", "enter60night, 29022", "enter83, 29181"})
        void run_shouldBeTakenByTheDeath_andCloseAfterTheKill(String link, int zakenId) {
            when(leader.isGM()).thenReturn(true);
            enter(link);
            final Attackable zaken = stage.last(zakenId);

            try (MockedStatic<Reentries> locks = mockStatic(Reentries.class)) {
                stage.dieUntold(zaken);
                locks.verify(() -> Reentries.lockRunOf(zaken));
            }
            verify(stage.dungeon(), never()).setDuration(anyInt());
            play.kill(leader, zaken);

            verify(stage.dungeon()).setDuration(7 * 60_000);
            verify(stage.dungeon()).setEmptyDestroyTime(0);
        }

        @ParameterizedTest(name = "after {0} ms, roll {1}: {2}")
        @CsvSource({
            "300000, 49, 15763",
            "300000, 50,",
            "300001, 29, 15764",
            "300001, 30,",
            "600000, 29, 15764",
            "600001, 24, 15763",
            "600001, 25,",
            "900000, 24, 15763",
            "900001, 0,"
        })
        void strongZaken_shouldGiveAPrize_byTheTimeTheRaidHasTaken(long millis, int rolled, Integer prize) {
            enter(FOR_THE_STRONG);
            time.advance(Duration.ofMillis(millis));
            roll = rolled;

            stage.kill(leader, stage.last(ZAKEN_FOR_THE_STRONG));

            if (prize != null) {
                raid.forEach(player -> verify(items).give(player, prize, 1));
            }
            verifyNoMoreInteractions(items);
        }

        @Test
        void prize_shouldGoOnlyToTheRaidNearZaken() {
            enter(FOR_THE_STRONG);
            final Attackable zaken = stage.last(ZAKEN_FOR_THE_STRONG);
            when(raid.get(2).isInsideRadius3D(zaken, 1_500)).thenReturn(false);
            stage.put(raid.get(3), OPEN_WORLD);
            final Player visitor = stage.player("Visitor");
            stage.put(visitor, run());

            stage.kill(leader, zaken);

            verify(items).give(leader, RING, 1);
            verify(items).give(fighter, RING, 1);
            verify(items, never()).give(eq(raid.get(2)), anyInt(), anyLong());
            verify(items, never()).give(eq(raid.get(3)), anyInt(), anyLong());
            verify(items, never()).give(eq(visitor), anyInt(), anyLong());
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"enter60, 29176", "enter60night, 29022"})
        void zaken_shouldGiveNoPrize_toTheOthers(String link, int zakenId) {
            when(leader.isGM()).thenReturn(true);
            enter(link);

            stage.kill(leader, stage.last(zakenId));

            verifyNoInteractions(items);
        }

        @ParameterizedTest
        @ValueSource(ints = {ZAKEN_BY_DAY, ZAKEN_FOR_THE_STRONG})
        void run_shouldGoOn_whenZakenDiesElsewhere(int zakenId) {
            enter(BY_DAY);

            stage.kill(leader, stage.bring(zakenId, OPEN_WORLD));

            verify(stage.dungeon(), never()).setDuration(anyInt());
            verifyNoInteractions(items);
        }
    }
}
