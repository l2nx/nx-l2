/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00386_StolenDignity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00386_StolenDignityTest {
    private static final String NAME = "Q00386_StolenDignity";
    private static final int ROMP = 30843;
    private static final int CRIMSON_DRAKE = 20670;
    private static final int ORE = 6363;

    private static final String BET = "8";
    private static final String QUIT = "6";
    /** The link of the number 1 on the page of the first pick, of the next ones and of the last one. */
    private static final int FIRST_PICK = 10;

    private static final int NEXT_PICK = 19;
    private static final int LAST_PICK = 55;
    private static final String FIRST_PAGE = "30843-12.html";
    private static final String NOTHING_HERE = "noquest.htm";

    private static final List<Integer> PRIZES = List.of(
            5529, 5532, 5533, 5534, 5535, 5536, 5537, 5538, 5539, 5541, 5542, 5543, 5544, 5545, 5546, 5547, 5548, 8331,
            8341, 8342, 8349, 8346, 8712, 8713, 8714, 8715, 8716, 8717, 8718, 8719, 8720, 8721, 8722);

    private final Bag bag = spy(new Bag());
    private final RandomGenerator random = mock(RandomGenerator.class);
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        // Leaves every number at its place: the number 1 lies in the first cell, the 9 in the last one.
        when(random.nextInt(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) - 1);
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00386_StolenDignity(new Quests(), bag));
        IntStream.rangeClosed(13, 25).forEach(this::writeThePage);
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @Test
    void romp_shouldRefuse_belowLevel58() {
        when(player.getLevel()).thenReturn(57);

        play.talk(player, ROMP);
        play.click(player, ROMP, "QUEST_ACCEPTED");
        play.talk(player, ROMP);

        assertThat(play.pagesOf(player)).containsExactly("30843-04.html", "30843-04.html", "30843-04.html");
    }

    @Test
    void romp_shouldAskForTheOre_fromLevel58() {
        when(player.getLevel()).thenReturn(58);

        play.talk(player, ROMP);
        play.click(player, ROMP, "5");
        clickTwice("QUEST_ACCEPTED");
        play.talk(player, ROMP);
        play.click(player, ROMP, "3");
        play.click(player, ROMP, "9");
        play.click(player, ROMP, "30843-07.html");

        verify(player).tell(new TutorialMarkShown(386));
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30843-01.htm",
                        "30843-03.html",
                        "30843-05.htm",
                        "30843-06.html",
                        "30843-09a.htm",
                        "30843-09.html",
                        "30843-07.html");
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20670, 0.021",
        "20671, 0.211",
        "20954, 0.184",
        "20956, 0.216",
        "20958, 0.17",
        "20959, 0.273",
        "20960, 0.149",
        "20963, 0.199",
        "20967, 0.257",
        "20969, 0.205",
        "20970, 0.208",
        "20971, 0.299",
        "20974, 0.44",
        "20975, 0.39",
        "21001, 0.214",
        "21003, 0.173",
        "21005, 0.211",
        "21020, 0.478",
        "21021, 0.234",
        "21108, 0.245",
        "21110, 0.26",
        "21113, 0.37",
        "21114, 0.352",
        "21116, 0.487",
        "21258, 0.487",
        "21259, 0.487"
    })
    void monster_shouldGiveAnOre_withItsChance_andWithoutALimit(int monster, double chance) {
        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();
        started();
        bag.with(ORE, 100);

        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(ORE, 102L));
        assertThat(bag.chanceOf(ORE)).isEqualTo(chance);
    }

    @Test
    void ore_shouldGoToThePartyMemberOnTheQuest_whoeverKills() {
        started();
        final Player killer = play.player();
        when(killer.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);

        for (int kill = 0; kill < 10; kill++) {
            play.kill(killer, CRIMSON_DRAKE);
        }

        verify(bag, times(10))
                .collect(eq(player), any(), eq(ORE), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(killer), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    @Test
    void romp_shouldNotPlay_for99Ores() {
        started();
        bag.with(ORE, 99);

        play.talk(player, ROMP);
        play.click(player, ROMP, BET);
        pick(FIRST_PICK, 1);

        assertThat(bag.content()).isEqualTo(Map.of(ORE, 99L));
        assertThat(play.pagesOf(player)).containsExactly("30843-06.html", "30843-11.html", NOTHING_HERE);
    }

    @Test
    void romp_shouldTakeOneStake_forOneGame() {
        started();
        bag.with(ORE, 250);

        play.talk(player, ROMP);
        clickTwice(BET);
        pick(FIRST_PICK, 5);
        play.click(player, ROMP, BET);

        assertThat(bag.content()).isEqualTo(Map.of(ORE, 150L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30843-07.html", FIRST_PAGE, FIRST_PAGE, "30843-13.html ????5????", "30843-13.html ????5????");
    }

    /** The numbers lie in order, so that a line is 123, 456, 789, 147, 258, 369, 159 or 357. */
    @ParameterizedTest(name = "the numbers {0}")
    @CsvSource({
        "123457, 22, 4",
        "123569, 22, 4",
        "145789, 22, 4",
        "356789, 22, 4",
        "134569, 22, 4",
        "145679, 22, 4",
        "123579, 22, 4",
        "123589, 22, 4",
        "123456, 23, 0",
        "123489, 23, 0",
        "234678, 24, 10",
        "124689, 24, 10"
    })
    void game_shouldPayForThreeLines_andForNone(String numbers, int page, long parts) {
        started();
        bag.with(ORE, 100);
        when(random.nextInt(33)).thenReturn(0);

        play.click(player, ROMP, BET);
        pickAll(numbers);
        final int last = numbers.charAt(5) - '0';
        pick(LAST_PICK, last);

        assertThat(bag.content()).isEqualTo(parts == 0 ? Map.of() : Map.of(5529, parts));
        assertThat(play.pagesOf(player)).endsWith(uncovered(page, "123456789", numbers), NOTHING_HERE);
    }

    static IntStream drawsOfAPrize() {
        return IntStream.range(0, 33);
    }

    @ParameterizedTest(name = "a draw of {0}")
    @MethodSource("drawsOfAPrize")
    void prize_shouldBeOneOf33Parts(int draw) {
        started();
        bag.with(ORE, 200);
        when(random.nextInt(33)).thenReturn(draw);

        play.click(player, ROMP, BET);
        pickAll("123457");
        play.click(player, ROMP, BET);
        pickAll("234678");

        assertThat(bag.content()).isEqualTo(Map.of(PRIZES.get(draw), 14L));
    }

    @Test
    void game_shouldAskAgain_forANumberPickedAlready() {
        started();
        bag.with(ORE, 100);

        play.click(player, ROMP, BET);
        pick(FIRST_PICK, 9);
        pick(NEXT_PICK, 9);
        pick(NEXT_PICK, 8);
        pick(NEXT_PICK, 9);
        pick(NEXT_PICK, 4);
        pick(NEXT_PICK, 8);
        pick(NEXT_PICK, 3);
        pick(NEXT_PICK, 4);
        pick(NEXT_PICK, 2);
        pick(LAST_PICK, 3);
        pick(LAST_PICK, 1);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly(
                        FIRST_PAGE,
                        "30843-13.html ????????9",
                        "30843-15.html ????????9",
                        "30843-14.html ???????89",
                        "30843-17.html ???????89",
                        "30843-16.html ???4???89",
                        "30843-19.html ???4???89",
                        "30843-18.html ??34???89",
                        "30843-21.html ??34???89",
                        "30843-20.html ?234???89",
                        "30843-25.html ?234???89",
                        uncovered(23, "123456789", "123489"));
    }

    @Test
    void board_shouldBeDrawn_andTheLinesBeCountedOnIt() {
        started();
        bag.with(ORE, 100);
        // Every step of the shuffle takes the first number.
        when(random.nextInt(anyInt())).thenReturn(0);

        play.click(player, ROMP, BET);
        pick(FIRST_PICK, 2);
        pick(NEXT_PICK, 3);
        pick(NEXT_PICK, 4);
        pick(NEXT_PICK, 5);
        pick(NEXT_PICK, 6);
        pick(LAST_PICK, 8);

        assertThat(bag.content()).isEqualTo(Map.of(5529, 4L));
        assertThat(play.pagesOf(player))
                .contains("30843-20.html 23456????")
                .endsWith(uncovered(22, "234567891", "234568"));
    }

    @Test
    void linkOutOfTurn_shouldOnlyShowTheOpenGame() {
        started();
        bag.with(ORE, 100);

        play.click(player, ROMP, BET);
        pick(NEXT_PICK, 2);
        pick(LAST_PICK, 2);
        pick(FIRST_PICK, 1);
        pick(FIRST_PICK, 2);
        pick(LAST_PICK, 2);
        for (int number = 2; number <= 5; number++) {
            pick(NEXT_PICK, number);
        }
        pick(FIRST_PICK, 6);
        pick(NEXT_PICK, 6);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly(
                        FIRST_PAGE,
                        FIRST_PAGE,
                        FIRST_PAGE,
                        "30843-13.html 1????????",
                        "30843-13.html 1????????",
                        "30843-13.html 1????????",
                        "30843-14.html 12???????",
                        "30843-16.html 123??????",
                        "30843-18.html 1234?????",
                        "30843-20.html 12345????",
                        "30843-20.html 12345????",
                        "30843-20.html 12345????");
    }

    @ParameterizedTest(name = "the link {0}")
    @CsvSource({"10", "18", "19", "27", "55", "63"})
    void number_shouldDoNothing_withoutAGame(String link) {
        play.click(player, ROMP, link);
        started();

        play.click(player, ROMP, link);

        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void closedWindow_shouldOpenAgainAtTheSamePick() {
        started();
        bag.with(ORE, 100);
        when(random.nextInt(33)).thenReturn(0);

        play.click(player, ROMP, BET);
        play.talk(player, ROMP);
        pick(FIRST_PICK, 1);
        play.talk(player, ROMP);
        for (int number = 2; number <= 5; number++) {
            pick(NEXT_PICK, number);
            play.talk(player, ROMP);
        }
        pick(LAST_PICK, 7);
        play.talk(player, ROMP);

        assertThat(bag.content()).isEqualTo(Map.of(5529, 4L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        FIRST_PAGE,
                        FIRST_PAGE,
                        "30843-13.html 1????????",
                        "30843-13.html 1????????",
                        "30843-14.html 12???????",
                        "30843-14.html 12???????",
                        "30843-16.html 123??????",
                        "30843-16.html 123??????",
                        "30843-18.html 1234?????",
                        "30843-18.html 1234?????",
                        "30843-20.html 12345????",
                        "30843-20.html 12345????",
                        uncovered(22, "123456789", "123457"),
                        "30843-06.html");
    }

    @Test
    void secondGame_shouldTakeAnotherStake_andBeginWithACoveredBoard() {
        started();
        bag.with(ORE, 200);

        play.click(player, ROMP, BET);
        pickAll("123456");
        assertThat(bag.content()).isEqualTo(Map.of(ORE, 100L));
        play.talk(player, ROMP);
        play.click(player, ROMP, BET);
        pick(FIRST_PICK, 6);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).endsWith("30843-07.html", FIRST_PAGE, "30843-13.html ?????6???");
    }

    @Test
    void quitting_shouldEndTheGame_andLeaveTheOtherOres() {
        when(player.getLevel()).thenReturn(58);
        started();
        bag.with(ORE, 210);
        play.click(player, ROMP, BET);
        pick(FIRST_PICK, 1);

        clickTwice(QUIT);
        pick(NEXT_PICK, 2);
        play.talk(player, ROMP);
        play.click(player, ROMP, "QUEST_ACCEPTED");
        pick(NEXT_PICK, 2);
        play.talk(player, ROMP);

        assertThat(bag.content()).isEqualTo(Map.of(ORE, 110L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        FIRST_PAGE,
                        "30843-13.html 1????????",
                        "30843-08.html",
                        "30843-01.htm",
                        "30843-05.htm",
                        NOTHING_HERE,
                        "30843-07.html");
    }

    @Test
    void ore_shouldStayWithThePlayer_whenTheQuestEnds() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).isNullOrEmpty();
    }

    private void writeThePage(int number) {
        final String page = "30843-" + number + ".html";
        final StringBuilder text = new StringBuilder(page).append(' ');
        for (int cell = 1; cell <= 9; cell++) {
            text.append("%Cell").append(cell).append('%');
            if ((number >= 22) && (number <= 24)) {
                text.append("(%FontColor").append(cell).append("%)");
            }
        }
        play.write(page, text.toString());
    }

    /** The page of the end, with the picked numbers in red. */
    private static String uncovered(int page, String board, String picked) {
        final StringBuilder text = new StringBuilder("30843-" + page + ".html ");
        for (char number : board.toCharArray()) {
            text.append(number).append(picked.indexOf(number) < 0 ? "(ffffff)" : "(ff0000)");
        }
        return text.toString();
    }

    /** Six numbers, each once. */
    private void pickAll(String numbers) {
        for (int i = 0; i < numbers.length(); i++) {
            final int page = i == 0 ? FIRST_PICK : i == 5 ? LAST_PICK : NEXT_PICK;
            pick(page, numbers.charAt(i) - '0');
        }
    }

    private void pick(int linkOfTheOne, int number) {
        play.click(player, ROMP, String.valueOf(linkOfTheOne + number - 1));
    }

    private void clickTwice(String link) {
        play.click(player, ROMP, link);
        play.click(player, ROMP, link);
    }

    private void started() {
        play.startQuest(player, NAME, 1);
    }
}
