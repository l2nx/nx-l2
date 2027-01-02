/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00343_UnderTheShadowOfTheIvoryTower;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.random.RandomGenerator;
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
class Q00343_UnderTheShadowOfTheIvoryTowerTest {
    private static final String NAME = "Q00343_UnderTheShadowOfTheIvoryTower";
    private static final int CEMA = 30834;
    private static final int ICARUS = 30835;
    private static final int MARSHA = 30934;
    private static final int TRUMPIN = 30935;
    private static final int GARGOYLE = 20563;
    private static final int ORB = 4364;
    private static final int LIQUEUR = 4365;
    private static final int ADENA = 57;

    private static final String BET = "30934-05.html";
    private static final String WATCH = "30934-08a.html";
    private static final String SCISSORS = "30934-11a.html";
    private static final String ROCK = "30934-12a.html";
    private static final String PAPER = "30934-13a.html";

    private static final String TOSS = "30935-03.html";
    private static final String HEADS = "30935-05.html";
    private static final String TAILS = "30935-07.html";
    private static final String TAKE_THE_PRIZE = "30935-09.html";

    private static final String NOTHING_HERE = "noquest.htm";

    private final Bag bag = new Bag();
    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Quests quests = new Quests();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00343_UnderTheShadowOfTheIvoryTower(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "wizard {0} of level {1}")
    @CsvSource({"false, 40, 30834-01.htm", "true, 39, 30834-02.htm", "true, 40, 30834-03.htm"})
    void cema_shouldAskWizards_fromLevel40(boolean wizard, int level, String page) {
        when(player.isInCategory(CategoryType.WIZARD_GROUP)).thenReturn(wizard);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, CEMA);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void offer_shouldBeReadPageByPage() {
        mayBegin();

        play.click(player, CEMA, "30834-04.htm");
        play.click(player, CEMA, "30834-04a.html");
        play.click(player, CEMA, "30834-05.htm");
        play.click(player, CEMA, "30834-06a.html");
        play.talk(player, CEMA);

        assertThat(play.pagesOf(player))
                .containsExactly("30834-04.htm", "30834-04a.html", "30834-05.htm", "30834-06a.html", "30834-06.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @Test
    void cema_shouldPayForTheOrbsOnce() {
        started();
        bag.with(ORB, 3);

        play.talk(player, CEMA);
        clickTwice(CEMA, "30834-08.html");

        assertThat(play.pagesOf(player)).containsExactly("30834-07.html", "30834-08.html", "30834-08a.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 360L));
    }

    @Test
    void quitting_shouldLeaveTheOrbsAndTheOffer_andForgetTheGames() {
        mayBegin();
        started();
        bag.with(ORB, 20);
        play.talk(player, MARSHA);
        play.click(player, MARSHA, BET);
        play.click(player, TRUMPIN, TOSS);
        bag.with(ORB, 3);

        play.click(player, CEMA, "30834-10.html");
        clickTwice(CEMA, "30834-11.html");
        play.talk(player, CEMA);
        play.click(player, CEMA, "30834-05.htm");
        play.talk(player, MARSHA);
        play.talk(player, TRUMPIN);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 3L));
        assertThat(play.pagesOf(player))
                .endsWith(
                        "30834-10.html",
                        "30834-11.html",
                        "30834-03.htm",
                        "30834-05.htm",
                        "30934-03.html",
                        "30935-01.html");
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"20563, 0.63, 12, 13", "20564, 0.63, 12, 13", "20565, 0.65, 12, 13", "20566, 0.68, 13, 14"})
    void monster_shouldGiveAnOrb_andMakeUpForALossOfMarsha(int monster, double chance, int makesUp, int doesNot) {
        started();
        set("lossesOfMarsha", 2);

        whenDrawn(100, doesNot);
        play.kill(player, monster);
        assertThat(get("lossesOfMarsha")).isEqualTo(2);
        whenDrawn(100, makesUp);
        play.kill(player, monster);
        assertThat(get("lossesOfMarsha")).isEqualTo(1);
        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(get("lossesOfMarsha")).isZero();
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 4L));
        assertThat(bag.chanceOf(ORB)).isEqualTo(chance);
    }

    @Test
    void monster_shouldGiveNothing_toAStranger() {
        play.kill(player, GARGOYLE);

        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({
        "0, 955, 1",
        "119, 955, 1",
        "120, 951, 1",
        "169, 951, 1",
        "170, 2511, 401",
        "329, 2511, 401",
        "330, 2510, 401",
        "559, 2510, 401",
        "560, 316, 1",
        "561, 316, 1",
        "562, 630, 1",
        "578, 630, 1",
        "579, 118, 1",
        "580, 885, 1",
        "581, 885, 1",
        "582, 103, 1",
        "583, 917, 1",
        "584, 917, 1",
        "585, 736, 1",
        "999, 736, 1"
    })
    void icarus_shouldGiveOneThing_forEachLiqueur(int draw, int gift, long count) {
        started();
        bag.with(LIQUEUR, 1);
        whenDrawn(1000, draw);

        clickTwice(ICARUS, "30835-02.html");

        assertThat(bag.content()).isEqualTo(Map.of(gift, count));
        assertThat(play.pagesOf(player)).containsExactly("30835-03.html", "30835-02.html");
    }

    @ParameterizedTest(name = "a draw of {0}")
    @ValueSource(ints = {170, 330})
    void icarus_shouldGiveUpTo600Shots(int draw) {
        started();
        bag.with(LIQUEUR, 2);
        whenDrawn(1000, draw);
        whenDrawn(200, 199);

        play.click(player, ICARUS, "30835-02.html");

        assertThat(bag.content()).containsEntry(LIQUEUR, 1L).containsValue(600L);
    }

    @Test
    void marsha_shouldTakeTheStakeOnce_andLeadOnAfterAClosedWindow() {
        started();
        bag.with(ORB, 20);

        play.talk(player, MARSHA);
        clickTwice(MARSHA, BET);
        play.talk(player, MARSHA);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 10L));
        whenDrawn(100, 0);
        whenDrawn(3, 1);
        play.click(player, MARSHA, WATCH);
        play.talk(player, MARSHA);
        play.click(player, MARSHA, BET);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 10L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30934-03.html",
                        "30934-07.html",
                        "30934-07.html",
                        "30934-07.html",
                        "30934-08b.html",
                        "30934-08b.html",
                        "30934-08b.html");
    }

    @Test
    void marsha_shouldNotPlay_withoutTheWholeStake() {
        started();
        bag.with(ORB, 9);
        play.talk(player, MARSHA);
        play.talk(player, MARSHA);

        play.click(player, MARSHA, BET);
        play.click(player, MARSHA, WATCH);
        play.click(player, MARSHA, SCISSORS);
        play.click(player, MARSHA, ROCK);
        play.click(player, MARSHA, PAPER);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 9L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30934-03.html",
                        "30934-04.html",
                        "30934-06.html",
                        NOTHING_HERE,
                        NOTHING_HERE,
                        NOTHING_HERE,
                        NOTHING_HERE);
    }

    @ParameterizedTest(name = "draws of {0} and {1}")
    @CsvSource({
        "0, 0, 30934-08a.html",
        "19, 1, 30934-08b.html",
        "19, 2, 30934-08c.html",
        "20, 0, 30934-09a.html",
        "49, 1, 30934-09b.html",
        "49, 2, 30934-09c.html",
        "50, 0, 30934-10.html",
        "99, 2, 30934-10.html"
    })
    void marsha_shouldGiveOneSign_forEachStake(int clearness, int which, String page) {
        started();
        betAndWatch(clearness, which);

        // One sign for each stake.
        whenDrawn(100, 0);
        whenDrawn(3, 2);
        play.click(player, MARSHA, WATCH);

        assertThat(play.pagesOf(player)).containsExactly("30934-07.html", page, page);
    }

    @ParameterizedTest(name = "{0} against the draw {1}")
    @CsvSource({
        "30934-11a.html, 0, 30934-11a.html, 10",
        "30934-11a.html, 1, 30934-11b.html, 0",
        "30934-11a.html, 2, 30934-11c.html, 20",
        "30934-12a.html, 0, 30934-12a.html, 20",
        "30934-12a.html, 1, 30934-12b.html, 10",
        "30934-12a.html, 2, 30934-12c.html, 0",
        "30934-13a.html, 0, 30934-13a.html, 0",
        "30934-13a.html, 1, 30934-13b.html, 20",
        "30934-13a.html, 2, 30934-13c.html, 10"
    })
    void hand_shouldWinTwoStakes_drawOne_orLose(String mine, int hers, String page, long orbs) {
        started();
        betAndWatch(50, 0);

        whenDrawn(3, hers);
        clickTwice(MARSHA, mine);
        play.click(player, MARSHA, WATCH);

        assertThat(play.pagesOf(player)).endsWith(page, NOTHING_HERE, NOTHING_HERE);
        assertThat(bag.count(player, ORB)).isEqualTo(orbs);
    }

    @ParameterizedTest(name = "the sign {0}, {1} and the draw {2}")
    @CsvSource({
        "0, 0, 0, 30934-11a.html",
        "0, 1, 0, 30934-11b.html",
        "0, 2, 0, 30934-11c.html",
        "20, 0, 0, 30934-11a.html",
        "20, 0, 1, 30934-11b.html",
        "20, 1, 0, 30934-11b.html",
        "20, 1, 1, 30934-11c.html",
        "20, 2, 0, 30934-11c.html",
        "20, 2, 1, 30934-11a.html"
    })
    void marsha_shouldShowWhatHerSignHasTold(int clearness, int which, int draw, String page) {
        started();
        betAndWatch(clearness, which);

        whenDrawn(2, draw);
        play.click(player, MARSHA, SCISSORS);

        assertThat(play.pagesOf(player)).last().isEqualTo(page);
    }

    @Test
    void hand_shouldNotCount_beforeTheSign() {
        started();
        bag.with(ORB, 10);
        play.click(player, MARSHA, BET);

        play.click(player, MARSHA, ROCK);
        play.talk(player, TRUMPIN);
        play.click(player, MARSHA, ROCK);

        assertThat(play.pagesOf(player)).containsExactly("30934-07.html", NOTHING_HERE, "30935-01.html", NOTHING_HERE);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void marsha_shouldRunOutOfOrbs_afterSixClearScissors_untilThePlayerHunts() {
        started();
        for (int game = 0; game < 6; game++) {
            betAndWatch(0, 0);
            play.click(player, MARSHA, PAPER);
            assertThat(bag.content()).isEmpty();
        }
        bag.with(ORB, 10);

        play.click(player, MARSHA, BET);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 10L));
        play.kill(player, GARGOYLE);
        play.click(player, MARSHA, BET);

        assertThat(play.pagesOf(player)).endsWith("30934-05.html", "30934-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L));
    }

    @Test
    void trumpin_shouldNotToss_withoutTheWholeStake() {
        started();
        bag.with(ORB, 9);

        play.talk(player, TRUMPIN);
        play.click(player, TRUMPIN, "30935-01b.html");
        play.click(player, TRUMPIN, TOSS);
        play.click(player, TRUMPIN, HEADS);
        play.click(player, TRUMPIN, TAILS);
        play.click(player, TRUMPIN, TAKE_THE_PRIZE);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 9L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30935-01.html", "30935-01b.html", "30935-03.html", NOTHING_HERE, NOTHING_HERE, NOTHING_HERE);
    }

    @Test
    void trumpin_shouldTakeTheStakeOnce_andLeadOnAfterAClosedWindow() {
        started();
        bag.with(ORB, 20);

        clickTwice(TRUMPIN, TOSS);
        play.talk(player, TRUMPIN);
        whenDrawn(2, 0);
        play.click(player, TRUMPIN, HEADS);
        play.talk(player, TRUMPIN);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 10L));
        assertThat(play.pagesOf(player))
                .containsExactly("30935-04.html", "30935-04.html", "30935-04.html", "30935-05.html", "30935-05.html");
    }

    @ParameterizedTest(name = "{0} when {1} is drawn")
    @CsvSource({"30935-05.html, 1, 30935-06.html", "30935-07.html, 0, 30935-07.html"})
    void wrongCall_shouldLoseTheStake_andTheRoundsBefore(String call, int side, String page) {
        started();
        bag.with(ORB, 10);
        winRounds(2, HEADS, 0);
        play.click(player, TRUMPIN, TOSS);

        whenDrawn(2, side);
        clickTwice(TRUMPIN, call);
        play.click(player, TRUMPIN, TAKE_THE_PRIZE);
        play.click(player, TRUMPIN, "30935-10.html");
        play.click(player, TRUMPIN, TOSS);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).endsWith(page, NOTHING_HERE, NOTHING_HERE, "30935-10.html", "30935-03.html");
    }

    @ParameterizedTest(name = "{0} rounds")
    @CsvSource({
        "1, 10, 30935-05.html, 30935-08.html, 30935-09.html",
        "2, 30, 30935-05a.html, 30935-08a.html, 30935-09a.html",
        "3, 70, 30935-05b.html, 30935-08b.html, 30935-09b.html",
        "4, 150, 30935-05c.html, 30935-08c.html, 30935-09c.html"
    })
    void prize_shouldBePaidOnce_withTheStake(int rounds, long prize, String byHeads, String byTails, String paid) {
        started();
        bag.with(ORB, 10);
        winRounds(rounds, HEADS, 0);
        assertThat(play.pagesOf(player)).last().isEqualTo(byHeads);
        assertThat(bag.content()).isEmpty();
        clickTwice(TRUMPIN, TAKE_THE_PRIZE);
        assertThat(play.pagesOf(player)).endsWith(paid, NOTHING_HERE);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 10 + prize));

        winRounds(rounds, TAILS, 1);
        assertThat(play.pagesOf(player)).last().isEqualTo(byTails);
        assertThat(bag.count(player, ORB)).isEqualTo(prize);
        clickTwice(TRUMPIN, TAKE_THE_PRIZE);

        assertThat(play.pagesOf(player)).endsWith(paid, NOTHING_HERE);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 10 + (2 * prize)));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"30935-05.html, 0, 30935-05d.html", "30935-07.html, 1, 30935-08d.html"})
    void fifthRound_shouldPayAtOnce_andEndTheGame(String call, int side, String page) {
        started();
        bag.with(ORB, 10);

        winRounds(5, call, side);
        play.click(player, TRUMPIN, TAKE_THE_PRIZE);
        play.click(player, TRUMPIN, call);
        play.talk(player, TRUMPIN);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 320L));
        assertThat(play.pagesOf(player)).endsWith(page, NOTHING_HERE, NOTHING_HERE, "30935-01.html");
    }

    @Test
    void nextRound_shouldCostNothing_andPutThePrizeAtStake() {
        started();
        bag.with(ORB, 15);
        winRounds(1, HEADS, 0);

        play.click(player, TRUMPIN, TOSS);
        play.click(player, TRUMPIN, TAKE_THE_PRIZE);

        assertThat(play.pagesOf(player)).endsWith("30935-04.html", NOTHING_HERE);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 5L));
    }

    @Test
    void gameOfMarsha_shouldNotChangeThatOfTrumpin() {
        started();
        betAndWatch(0, 2);
        play.click(player, MARSHA, SCISSORS);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 20L));

        play.click(player, TRUMPIN, TAKE_THE_PRIZE);

        assertThat(play.pagesOf(player)).last().isEqualTo(NOTHING_HERE);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 20L));
    }

    /** Brings the ten orbs for it. */
    private void betAndWatch(int clearness, int which) {
        bag.with(ORB, 10);
        play.click(player, MARSHA, BET);
        assertThat(bag.content()).isEmpty();
        whenDrawn(100, clearness);
        whenDrawn(3, which);
        play.click(player, MARSHA, WATCH);
    }

    private void winRounds(int rounds, String call, int side) {
        whenDrawn(2, side);
        for (int round = 0; round < rounds; round++) {
            play.click(player, TRUMPIN, TOSS);
            play.click(player, TRUMPIN, call);
        }
    }

    private void whenDrawn(int bound, int draw) {
        when(random.nextInt(bound)).thenReturn(draw);
    }

    private void mayBegin() {
        when(player.isInCategory(CategoryType.WIZARD_GROUP)).thenReturn(true);
        when(player.getLevel()).thenReturn(40);
    }

    private void started() {
        play.startQuest(player, NAME, 1);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void set(String counter, int value) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).set(QuestCounter.named(counter), value));
    }

    private int get(String counter) {
        return WorldLoopExtension.callInPass(() -> quests.byName(player, NAME).get(QuestCounter.named(counter)));
    }
}
