/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00384_WarehouseKeepersPastime;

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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00384_WarehouseKeepersPastimeTest {
    private static final String NAME = "Q00384_WarehouseKeepersPastime";
    private static final int CLIFF = 30182;
    private static final int BAXT = 30685;
    private static final int HUNTER_GARGOYLE = 20241;
    private static final int MEDAL = 5964;

    private static final String BET_10 = "7";
    private static final String BET_100 = "8";
    private static final String QUIT = "6";
    /** The link of the number 1 on the page of the first pick, of the next ones and of the last one. */
    private static final int FIRST_PICK = 10;

    private static final int NEXT_PICK = 19;
    private static final int LAST_PICK = 55;
    private static final String NOTHING_HERE = "noquest.htm";

    private final Quests quests = spy(new Quests());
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
        play = new ScriptPlay(new Q00384_WarehouseKeepersPastime(quests, bag));
        IntStream.rangeClosed(13, 25).forEach(number -> {
            writeThePage(CLIFF, number);
            writeThePage(BAXT, number);
        });
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @Test
    void cliff_shouldRefuse_belowLevel40() {
        when(player.getLevel()).thenReturn(39);

        play.talk(player, CLIFF);
        play.click(player, CLIFF, "4");
        play.click(player, CLIFF, "5");
        play.click(player, CLIFF, "QUEST_ACCEPTED");
        play.talk(player, CLIFF);
        play.talk(player, BAXT);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30182-04.html",
                        "30182-04.html",
                        "30182-04.html",
                        "30182-04.html",
                        "30182-04.html",
                        NOTHING_HERE);
    }

    @Test
    void cliff_shouldAskForTheMedals_fromLevel40() {
        when(player.getLevel()).thenReturn(40);

        play.talk(player, BAXT);
        play.talk(player, CLIFF);
        play.click(player, CLIFF, "4");
        play.click(player, CLIFF, "5");
        clickTwice(CLIFF, "QUEST_ACCEPTED");

        verify(player).tell(new TutorialMarkShown(384));
        verify(quests).playMilestone(player);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        assertThat(play.pagesOf(player))
                .containsExactly(NOTHING_HERE, "30182-01.htm", "30182-02.htm", "30182-03.htm", "30182-05.htm");
    }

    @ParameterizedTest(name = "the keeper {0}")
    @CsvSource({"30182, 30182-09a.htm", "30685, 30685-09a.html"})
    void keeper_shouldExplainTheGame(int keeper, String rulesWithoutAWayBack) {
        started();

        play.talk(player, keeper);
        play.click(player, keeper, "3");
        play.click(player, keeper, "9");
        play.click(player, keeper, keeper + "-07.html");

        assertThat(play.pagesOf(player))
                .containsExactly(keeper + "-06.html", rulesWithoutAWayBack, keeper + "-09.html", keeper + "-07.html");
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20241, 0.328",
        "20242, 0.35",
        "20243, 0.312",
        "20281, 0.35",
        "20282, 0.312",
        "20286, 0.328",
        "20556, 0.176",
        "20559, 0.226",
        "20605, 0.218",
        "20635, 0.216",
        "20668, 0.312",
        "20677, 0.522",
        "20758, 0.38",
        "20759, 0.39",
        "20760, 0.372",
        "20773, 0.802",
        "20774, 0.844",
        "20942, 0.118",
        "20943, 0.17",
        "20944, 0.144",
        "20945, 0.162",
        "20946, 0.25",
        "20947, 0.272",
        "20948, 0.27",
        "20949, 0.32",
        "20950, 0.346"
    })
    void monster_shouldGiveAMedal_withItsChance_andWithoutALimit(int monster, double chance) {
        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();
        started();
        bag.with(MEDAL, 100);

        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(MEDAL, 102L));
        assertThat(bag.chanceOf(MEDAL)).isEqualTo(chance);
    }

    @Test
    void medal_shouldGoToThePartyMemberOnTheQuest_whoeverKills() {
        started();
        final Player killer = killerWithAParty();

        for (int kill = 0; kill < 10; kill++) {
            play.kill(killer, HUNTER_GARGOYLE);
        }

        verifyMedals(player, 10);
        verifyMedals(killer, 0);
    }

    /** The killer has three lots of the four. */
    @ParameterizedTest(name = "the lot {0}")
    @CsvSource({"0, true", "2, true", "3, false"})
    void medal_shouldBeDrawn_amongThePartyMembersOnTheQuest(int lot, boolean forTheKiller) {
        started();
        final Player killer = killerWithAParty();
        play.startQuest(killer, NAME, 1);
        when(random.nextInt(4)).thenReturn(lot);

        play.kill(killer, HUNTER_GARGOYLE);

        verifyMedals(killer, forTheKiller ? 1 : 0);
        verifyMedals(player, forTheKiller ? 0 : 1);
    }

    @ParameterizedTest(name = "the keeper {0}")
    @ValueSource(ints = {CLIFF, BAXT})
    void keeper_shouldNotPlay_withOneMedalLessThanTheStake(int keeper) {
        started();
        bag.with(MEDAL, 9);

        play.talk(player, keeper);
        play.click(player, keeper, BET_10);
        bag.with(MEDAL, 90);
        play.talk(player, keeper);
        play.click(player, keeper, BET_100);
        pick(keeper, FIRST_PICK, 1);

        assertThat(bag.content()).isEqualTo(Map.of(MEDAL, 99L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        keeper + "-06.html",
                        keeper + "-11.html",
                        keeper + "-07.html",
                        keeper + "-11.html",
                        NOTHING_HERE);
    }

    @ParameterizedTest(name = "the keeper {0}, {1} medals")
    @CsvSource({"30182, 10, 7, 8, 10", "30182, 100, 8, 7, 12", "30685, 10, 7, 8, 10", "30685, 100, 8, 7, 12"})
    void keeper_shouldTakeOneStake_forOneGame(int keeper, int stake, String bet, String otherBet, int firstPage) {
        started();
        bag.with(MEDAL, stake);

        play.talk(player, keeper);
        play.click(player, keeper, bet);
        assertThat(bag.content()).isEmpty();
        bag.with(MEDAL, 500);
        clickTwice(keeper, bet);
        play.click(player, keeper, otherBet);
        pick(keeper, FIRST_PICK, 5);
        play.click(player, keeper, otherBet);

        assertThat(bag.content()).isEqualTo(Map.of(MEDAL, 500L));
        final String first = keeper + "-" + firstPage + ".html";
        final String second = keeper + "-13.html ????5????";
        assertThat(play.pagesOf(player))
                .containsExactly(keeper + "-07.html", first, first, first, first, second, second);
    }

    /** The first and the last draw of every prize. The numbers lie in order: 123457 makes three lines, 234678 none. */
    @ParameterizedTest(name = "{0} medals, the numbers {1}, a draw of {2}")
    @CsvSource({
        "10, 123457, 0, 1888",
        "10, 123457, 15, 1888",
        "10, 123457, 16, 1887",
        "10, 123457, 31, 1887",
        "10, 123457, 32, 1894",
        "10, 123457, 49, 1894",
        "10, 123457, 50, 952",
        "10, 123457, 79, 952",
        "10, 123457, 80, 1890",
        "10, 123457, 88, 1890",
        "10, 123457, 89, 1893",
        "10, 123457, 97, 1893",
        "10, 123457, 98, 951",
        "10, 123457, 99, 951",
        "100, 123457, 0, 883",
        "100, 123457, 49, 883",
        "100, 123457, 50, 951",
        "100, 123457, 79, 951",
        "100, 123457, 80, 852",
        "100, 123457, 97, 852",
        "100, 123457, 98, 401",
        "100, 123457, 99, 401",
        "10, 234678, 0, 4041",
        "10, 234678, 49, 4041",
        "10, 234678, 50, 952",
        "10, 234678, 79, 952",
        "10, 234678, 80, 1892",
        "10, 234678, 97, 1892",
        "10, 234678, 98, 917",
        "10, 234678, 99, 917",
        "100, 234678, 0, 951",
        "100, 234678, 49, 951",
        "100, 234678, 50, 500",
        "100, 234678, 79, 500",
        "100, 234678, 80, 2437 2463",
        "100, 234678, 97, 2437 2463",
        "100, 234678, 98, 135",
        "100, 234678, 99, 135"
    })
    void prize_shouldFollowTheStakeTheLinesAndTheDraw(int stake, String numbers, int draw, String prizes) {
        started();
        bag.with(MEDAL, stake);
        when(random.nextInt(100)).thenReturn(draw);

        play.click(player, CLIFF, betOf(stake));
        pickAll(CLIFF, numbers);

        assertThat(bag.content()).isEqualTo(oneOfEach(prizes));
    }

    @ParameterizedTest(name = "the keeper {0}, {1} medals, the numbers {2}")
    @CsvSource({
        "30182, 10, 123457, 22, 1888",
        "30182, 10, 234678, 24, 4041",
        "30182, 100, 123457, 22, 883",
        "30182, 100, 234678, 24, 951",
        "30685, 10, 123457, 22, 1888",
        "30685, 10, 234678, 24, 4041",
        "30685, 100, 123457, 22, 883",
        "30685, 100, 234678, 24, 951"
    })
    void game_shouldPayOnce_forThreeLinesAndForNone(int keeper, int stake, String numbers, int page, String prize) {
        started();
        bag.with(MEDAL, stake);
        when(random.nextInt(100)).thenReturn(0);

        play.click(player, keeper, betOf(stake));
        pickAll(keeper, numbers);
        pick(keeper, LAST_PICK, numbers.charAt(5) - '0');
        pick(keeper, LAST_PICK, 9);
        play.talk(player, keeper);

        assertThat(bag.content()).isEqualTo(oneOfEach(prize));
        assertThat(play.pagesOf(player))
                .endsWith(uncovered(keeper, page, numbers), NOTHING_HERE, NOTHING_HERE, keeper + "-06.html");
    }

    /** One line and two. */
    @ParameterizedTest(name = "the keeper {0}, {1} medals, the numbers {2}")
    @CsvSource({
        "30182, 10, 123489",
        "30182, 10, 123456",
        "30182, 100, 123489",
        "30182, 100, 123456",
        "30685, 10, 123489",
        "30685, 10, 123456",
        "30685, 100, 123489",
        "30685, 100, 123456"
    })
    void game_shouldPayNothing_forOneLineAndForTwo(int keeper, int stake, String numbers) {
        started();
        bag.with(MEDAL, stake);

        play.click(player, keeper, betOf(stake));
        pickAll(keeper, numbers);
        pick(keeper, LAST_PICK, 7);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).endsWith(uncovered(keeper, 23, numbers), NOTHING_HERE);
    }

    @ParameterizedTest(name = "the keeper {0}")
    @ValueSource(ints = {CLIFF, BAXT})
    void game_shouldAskAgain_forANumberPickedAlready(int keeper) {
        started();
        bag.with(MEDAL, 10);

        play.click(player, keeper, BET_10);
        pick(keeper, FIRST_PICK, 9);
        pick(keeper, NEXT_PICK, 9);
        pick(keeper, NEXT_PICK, 8);
        pick(keeper, NEXT_PICK, 9);
        pick(keeper, NEXT_PICK, 4);
        pick(keeper, NEXT_PICK, 8);
        pick(keeper, NEXT_PICK, 3);
        pick(keeper, NEXT_PICK, 4);
        pick(keeper, NEXT_PICK, 2);
        pick(keeper, LAST_PICK, 3);
        pick(keeper, LAST_PICK, 1);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly(
                        keeper + "-10.html",
                        keeper + "-13.html ????????9",
                        keeper + "-15.html ????????9",
                        keeper + "-14.html ???????89",
                        keeper + "-17.html ???????89",
                        keeper + "-16.html ???4???89",
                        keeper + "-19.html ???4???89",
                        keeper + "-18.html ??34???89",
                        keeper + "-21.html ??34???89",
                        keeper + "-20.html ?234???89",
                        keeper + "-25.html ?234???89",
                        uncovered(keeper, 23, "123489"));
    }

    @ParameterizedTest(name = "the keeper {0}")
    @ValueSource(ints = {CLIFF, BAXT})
    void linkOutOfTurn_shouldOnlyShowTheOpenGame(int keeper) {
        started();
        bag.with(MEDAL, 100);

        play.click(player, keeper, BET_100);
        pick(keeper, NEXT_PICK, 2);
        pick(keeper, LAST_PICK, 2);
        pick(keeper, FIRST_PICK, 1);
        pick(keeper, FIRST_PICK, 2);
        pick(keeper, LAST_PICK, 2);
        for (int number = 2; number <= 5; number++) {
            pick(keeper, NEXT_PICK, number);
        }
        pick(keeper, FIRST_PICK, 7);
        pick(keeper, NEXT_PICK, 7);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly(
                        keeper + "-12.html",
                        keeper + "-12.html",
                        keeper + "-12.html",
                        keeper + "-13.html 1????????",
                        keeper + "-13.html 1????????",
                        keeper + "-13.html 1????????",
                        keeper + "-14.html 12???????",
                        keeper + "-16.html 123??????",
                        keeper + "-18.html 1234?????",
                        keeper + "-20.html 12345????",
                        keeper + "-20.html 12345????",
                        keeper + "-20.html 12345????");
    }

    @ParameterizedTest(name = "the keeper {0}, the link {1}")
    @CsvSource({
        "30182, 10", "30182, 18", "30182, 19", "30182, 27", "30182, 55", "30182, 63",
        "30685, 10", "30685, 18", "30685, 19", "30685, 27", "30685, 55", "30685, 63"
    })
    void number_shouldDoNothing_withoutAGame(int keeper, String link) {
        play.click(player, keeper, link);
        started();

        play.click(player, keeper, link);

        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE);
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "the keeper {0}, {1} medals")
    @CsvSource({"30182, 10, 10, 1888", "30182, 100, 12, 883", "30685, 10, 10, 1888", "30685, 100, 12, 883"})
    void closedWindow_shouldOpenAgainAtTheSamePick(int keeper, int stake, int firstPage, String prize) {
        started();
        bag.with(MEDAL, stake);
        when(random.nextInt(100)).thenReturn(0);

        play.click(player, keeper, betOf(stake));
        play.talk(player, keeper);
        pick(keeper, FIRST_PICK, 1);
        play.talk(player, keeper);
        for (int number = 2; number <= 5; number++) {
            pick(keeper, NEXT_PICK, number);
            play.talk(player, keeper);
        }
        pick(keeper, LAST_PICK, 7);
        play.talk(player, keeper);

        assertThat(bag.content()).isEqualTo(oneOfEach(prize));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        keeper + "-" + firstPage + ".html",
                        keeper + "-" + firstPage + ".html",
                        keeper + "-13.html 1????????",
                        keeper + "-13.html 1????????",
                        keeper + "-14.html 12???????",
                        keeper + "-14.html 12???????",
                        keeper + "-16.html 123??????",
                        keeper + "-16.html 123??????",
                        keeper + "-18.html 1234?????",
                        keeper + "-18.html 1234?????",
                        keeper + "-20.html 12345????",
                        keeper + "-20.html 12345????",
                        uncovered(keeper, 22, "123457"),
                        keeper + "-06.html");
    }

    /** The other keeper takes no second stake, shows the same board and pays for the stake the first one took. */
    @ParameterizedTest(name = "begun at the keeper {0} with {2} medals")
    @CsvSource({
        "30182, 30685, 10, 10, 1888",
        "30182, 30685, 100, 12, 883",
        "30685, 30182, 10, 10, 1888",
        "30685, 30182, 100, 12, 883"
    })
    void game_shouldGoOnAtTheOtherKeeper(int first, int other, int stake, int firstPage, String prize) {
        started();
        bag.with(MEDAL, stake);
        when(random.nextInt(100)).thenReturn(0);

        play.click(player, first, betOf(stake));
        bag.with(MEDAL, 200);
        play.talk(player, other);
        play.click(player, other, BET_10);
        play.click(player, other, BET_100);
        pick(other, FIRST_PICK, 1);
        pick(first, NEXT_PICK, 2);
        pick(other, NEXT_PICK, 3);
        pick(other, NEXT_PICK, 4);
        pick(first, NEXT_PICK, 5);
        play.talk(player, other);
        pick(other, LAST_PICK, 7);
        pick(first, LAST_PICK, 7);
        play.talk(player, first);

        assertThat(bag.content()).isEqualTo(Map.of(MEDAL, 200L, Integer.parseInt(prize), 1L));
        final String waiting = "-" + firstPage + ".html";
        assertThat(play.pagesOf(player))
                .containsExactly(
                        first + waiting,
                        other + waiting,
                        other + waiting,
                        other + waiting,
                        other + "-13.html 1????????",
                        first + "-14.html 12???????",
                        other + "-16.html 123??????",
                        other + "-18.html 1234?????",
                        first + "-20.html 12345????",
                        other + "-20.html 12345????",
                        uncovered(other, 22, "123457"),
                        NOTHING_HERE,
                        first + "-07.html");
    }

    @ParameterizedTest(name = "{0} medals, then {1}")
    @CsvSource({"10, 100, 1888 951, 12", "100, 10, 883 4041, 10"})
    void secondGame_shouldTakeItsOwnStake_andBeginWithACoveredBoard(
            int stake, int secondStake, String prizes, int secondFirstPage) {
        started();
        bag.with(MEDAL, 110);
        when(random.nextInt(100)).thenReturn(0);

        play.click(player, CLIFF, betOf(stake));
        pickAll(CLIFF, "123457");
        assertThat(bag.count(player, MEDAL)).isEqualTo(secondStake);
        play.talk(player, CLIFF);
        play.click(player, CLIFF, betOf(secondStake));
        pick(CLIFF, FIRST_PICK, 7);
        assertThat(play.pagesOf(player))
                .endsWith("30182-07.html", "30182-" + secondFirstPage + ".html", "30182-13.html ??????7??");
        for (int number : List.of(2, 3, 4, 6)) {
            pick(CLIFF, NEXT_PICK, number);
        }
        pick(CLIFF, LAST_PICK, 8);

        assertThat(bag.content()).isEqualTo(oneOfEach(prizes));
    }

    @ParameterizedTest(name = "the keeper {0}")
    @ValueSource(ints = {CLIFF, BAXT})
    void quitting_shouldEndTheGame_andTheQuestMayBeginAgain(int keeper) {
        when(player.getLevel()).thenReturn(40);
        started();
        bag.with(MEDAL, 100);
        play.click(player, keeper, BET_100);
        pick(keeper, FIRST_PICK, 1);

        clickTwice(keeper, QUIT);
        pick(keeper, NEXT_PICK, 2);
        play.talk(player, CLIFF);
        play.click(player, CLIFF, "QUEST_ACCEPTED");
        pick(keeper, NEXT_PICK, 2);
        play.talk(player, keeper);
        bag.with(MEDAL, 10);
        play.click(player, keeper, BET_10);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly(
                        keeper + "-12.html",
                        keeper + "-13.html 1????????",
                        keeper + "-08.html",
                        "30182-01.htm",
                        "30182-05.htm",
                        NOTHING_HERE,
                        keeper + "-06.html",
                        keeper + "-10.html");
    }

    @Test
    void medals_shouldLeaveThePlayer_withTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactly(MEDAL);
    }

    /** They have the step, but neither a board nor a stake is written down as the quest does it now. */
    @ParameterizedTest(name = "the keeper {0}")
    @ValueSource(ints = {CLIFF, BAXT})
    void playerOfTheOldQuest_shouldGoOnWithTheHunt(int keeper) {
        started();

        play.talk(player, keeper);
        pick(keeper, NEXT_PICK, 1);
        for (int kill = 0; kill < 10; kill++) {
            play.kill(player, HUNTER_GARGOYLE);
        }
        play.talk(player, keeper);
        play.click(player, keeper, BET_10);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly(keeper + "-06.html", NOTHING_HERE, keeper + "-07.html", keeper + "-10.html");
    }

    private void writeThePage(int keeper, int number) {
        final String page = keeper + "-" + number + ".html";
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
    private static String uncovered(int keeper, int page, String picked) {
        final StringBuilder text = new StringBuilder(keeper + "-" + page + ".html ");
        for (char number = '1'; number <= '9'; number++) {
            text.append(number).append(picked.indexOf(number) < 0 ? "(ffffff)" : "(ff0000)");
        }
        return text.toString();
    }

    private static String betOf(int stake) {
        return stake == 10 ? BET_10 : BET_100;
    }

    private static Map<Integer, Long> oneOfEach(String itemIds) {
        return Arrays.stream(itemIds.split(" "))
                .map(Integer::valueOf)
                .collect(Collectors.toMap(Function.identity(), _ -> 1L));
    }

    /** Six numbers, each once. */
    private void pickAll(int keeper, String numbers) {
        for (int i = 0; i < numbers.length(); i++) {
            final int page = i == 0 ? FIRST_PICK : i == 5 ? LAST_PICK : NEXT_PICK;
            pick(keeper, page, numbers.charAt(i) - '0');
        }
    }

    private void pick(int keeper, int linkOfTheOne, int number) {
        play.click(player, keeper, String.valueOf(linkOfTheOne + number - 1));
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void started() {
        play.startQuest(player, NAME, 1);
    }

    /** In one party with the player. */
    private Player killerWithAParty() {
        final Player killer = play.player();
        when(killer.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        return killer;
    }

    private void verifyMedals(Player receiver, int count) {
        verify(bag, times(count))
                .collect(eq(receiver), any(), eq(MEDAL), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }
}
