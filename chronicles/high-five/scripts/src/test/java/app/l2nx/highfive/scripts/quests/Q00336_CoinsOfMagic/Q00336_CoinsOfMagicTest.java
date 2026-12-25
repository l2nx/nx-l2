/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00336_CoinsOfMagic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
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
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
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
class Q00336_CoinsOfMagicTest {
    private static final String NAME = "Q00336_CoinsOfMagic";
    private static final int SORINT = 30232;
    private static final int BERNARD = 30702;
    private static final int HAGGER = 30183;
    private static final int PAGE = 30696;
    private static final int HARIT_SHAMAN = 20644;
    private static final int LAKIN = 20604;

    private static final int BLOOD_MEDUSA = 3472;
    private static final int BLOOD_WEREWOLF = 3473;
    private static final int GOLD_WYVERN = 3482;
    private static final int GOLD_DRAKE = 3485;
    private static final int DIAGRAM = 3811;
    private static final int KALDIS = 3812;
    private static final int CARD_1 = 3813;
    private static final int CARD_2 = 3814;
    private static final int CARD_3 = 3815;
    private static final List<Integer> COINS_FOR_LEVEL_2 = List.of(3473, 3475, 3483, 3485, 3491, 3494);
    private static final List<Integer> COINS_FOR_LEVEL_1 = List.of(3474, 3476, 3484, 3486, 3492, 3495);

    /** The Gold Drake, the first coin on the list of Hagger. */
    private static final String FIRST_COIN = "1";

    private static final String GAME_OF_TWO_TRIES = "6";
    private static final int STAKE_FOR_TWO_TRIES = 4;
    private static final String RAISE_MY_LEVEL = "5";
    private static final String LEAVE = "100";
    private static final String NOTHING_HERE = "noquest.htm";

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00336_CoinsOfMagic(new Quests(), bag));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"39, 30232-01.htm, 30232-01.htm", "40, 30232-02.htm, 30232-05.htm"})
    void sorint_shouldAskForTheCoin_fromLevel40(int level, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, SORINT);
        play.click(player, SORINT, "QUEST_ACCEPTED");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    /** Each handover twice: the second time gives nothing. */
    @Test
    void errand_shouldLeadIntoTheGuild() {
        when(player.getLevel()).thenReturn(40);
        play.click(player, SORINT, "1");
        play.click(player, SORINT, "2");
        clickTwice(SORINT, "QUEST_ACCEPTED");
        assertThat(bag.content()).isEqualTo(Map.of(DIAGRAM, 1L));
        assertThat(step()).isEqualTo(1);

        play.talk(player, SORINT);
        play.talk(player, BERNARD);
        play.click(player, BERNARD, "1");
        clickTwice(BERNARD, "2");
        assertThat(step()).isEqualTo(2);
        play.talk(player, BERNARD);
        play.talk(player, SORINT);
        play.kill(player, HARIT_SHAMAN);
        assertThat(step()).isEqualTo(3);
        play.talk(player, BERNARD);
        play.talk(player, SORINT);
        assertThat(step()).isEqualTo(4);
        play.talk(player, SORINT);

        assertThat(bag.content()).isEqualTo(Map.of(CARD_3, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30232-03.html",
                        "30232-04.html",
                        "30232-05.htm",
                        "30232-06.html",
                        "30702-01.html",
                        "30702-02.html",
                        "30702-03.html",
                        "30702-02a.html",
                        "30232-06.html",
                        "30702-02a.html",
                        "30232-07.html",
                        "30232-10.html");
        verify(player, times(4)).tell(new TutorialMarkShown(336));
    }

    @Test
    void bernard_shouldTellOfTheForest_afterTheOtherAnswerAsWell() {
        play.startQuest(player, NAME, 1);

        clickTwice(BERNARD, "3");

        assertThat(play.pagesOf(player)).containsExactly("30702-04.html");
        assertThat(step()).isEqualTo(2);
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20644, 20645})
    void lizardman_shouldGiveOneCoinOfKaldis_andAgainAfterItsLoss(int monster) {
        play.kill(player, monster);
        play.startQuest(player, NAME, 1);
        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();
        play.click(player, BERNARD, "2");

        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(bag.content()).isEqualTo(Map.of(KALDIS, 1L));
        assertThat(bag.chanceOf(KALDIS)).isEqualTo(0.063);
        assertThat(step()).isEqualTo(3);

        empty();
        play.talk(player, SORINT);
        play.kill(player, monster);
        play.talk(player, SORINT);
        play.kill(player, monster);

        assertThat(play.pagesOf(player)).containsExactly("30702-03.html", "30232-06.html", "30232-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(CARD_3, 1L));
    }

    @Test
    void coinOfKaldis_shouldGoToThePartyMemberWhoStillNeedsIt() {
        play.startQuest(player, NAME, 2);
        final Player sated = player(12);
        play.startQuest(sated, NAME, 3);
        doReturn(true).when(bag).has(sated, KALDIS);
        final Player novice = player(13);
        play.startQuest(novice, NAME, 1);
        final Player stranger = player(14);
        join(stranger, List.of(stranger, sated, novice, player));

        for (int kill = 0; kill < 5; kill++) {
            play.kill(stranger, HARIT_SHAMAN);
            bag.takeAll(player, KALDIS);
        }

        verifyCollected(player, KALDIS, 5);
        // Only one was left to draw from.
        verify(random, times(5)).nextInt(1);
    }

    @Test
    void coin_shouldGoToAMemberOfTheGuild() {
        play.startQuest(player, NAME, 4);
        final Player novice = player(12);
        play.startQuest(novice, NAME, 3);
        join(novice, List.of(novice, player));

        for (int kill = 0; kill < 5; kill++) {
            play.kill(novice, LAKIN);
        }

        verifyCollected(player, BLOOD_MEDUSA, 5);
        verify(bag, never())
                .collect(eq(novice), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    /** The coins, and how often a monster has one. */
    @ParameterizedTest(name = "the monster {0}")
    @CsvSource(textBlock = """
            20146, 3482, 0.08
            20161, 3490, 0.08
            20235, 3482, 0.07
            20240, 3482, 0.1
            20245, 3482, 0.1
            20276, 3482, 0.1
            20279, 3482, 0.07
            20280, 3482, 0.085
            20284, 3482, 0.1
            20568, 3490, 0.11
            20569, 3490, 0.12
            20572, 3490, 0.08
            20575, 3490, 0.09
            20576, 3490, 0.2
            20583, 3482, 0.08
            20584, 3472, 0.14
            20585, 3472, 0.14
            20587, 3472, 0.13
            20604, 3472, 0.06
            20663, 3472, 0.07
            20674, 3482, 0.21
            20678, 3472, 0.08
            20685, 3490, 0.07
            20954, 3490, 0.1
            20957, 3472, 0.11
            20959, 3490, 0.15
            20960, 3490, 0.08
            21003, 3472, 0.09
            21006, 3482, 0.14
            21008, 3472, 0.16
            21274, 3482, 0.11
            21275, 3482, 0.11
            21276, 3482, 0.1
            21278, 3482, 0.1
            21279, 3482, 0.1
            21280, 3482, 0.1
            21282, 3472, 0.1
            21283, 3472, 0.09
            21284, 3472, 0.09
            21286, 3482, 0.11
            21287, 3482, 0.11
            21288, 3482, 0.11
            21521, 3490, 0.15
            21522, 3490, 0.15
            21526, 3472, 0.16
            21531, 3472, 0.16
            21539, 3490, 0.21
            21540, 3490, 0.21
            21658, 3472, 0.16
            """)
    void monster_shouldGiveCoins_toMembersOnly(int monster, int coin, double chance) {
        play.kill(player, monster);
        play.startQuest(player, NAME, 3);
        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();

        bag.with(KALDIS, 1);
        play.talk(player, SORINT);
        empty();
        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(coin, 2L));
        assertThat(bag.chanceOf(coin)).isEqualTo(chance);
    }

    /** With nothing but the step. */
    @ParameterizedTest(name = "step {0}")
    @CsvSource({
        "1, 30232-06.html, 30702-01.html,",
        "2, 30232-06.html, 30702-02a.html,",
        "3, 30232-06.html, 30702-02a.html,",
        "4, 30232-10.html, 30702-05.html, 3815",
        "5, 30232-10.html, 30702-05.html, 3815",
        "6, 30232-10.html, 30702-05.html, 3815",
        "7, 30232-10.html, 30702-05.html, 3815",
        "8, 30232-10.html, 30702-05.html, 3815",
        "9, 30232-11.html, 30702-05.html, 3814",
        "10, 30232-11.html, 30702-05.html, 3814",
        "11, 30232-12.html, 30702-05.html, 3813"
    })
    void talk_shouldLeadOn_withAnEmptyBag(int step, String sorint, String bernard, Integer card) {
        play.startQuest(player, NAME, step);

        play.talk(player, SORINT);
        play.talk(player, SORINT);
        play.talk(player, BERNARD);

        assertThat(play.pagesOf(player)).containsExactly(sorint, sorint, bernard);
        assertThat(bag.content()).isEqualTo(card == null ? Map.of() : Map.of(card, 1L));
        assertThat(step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "the link {1} of the NPC {0} at the step {3}")
    @CsvSource({
        "30232, 11, 30232-23.html, 4, 5",
        "30232, 11, 30232-23.html, 5, 5",
        "30232, 11, 30232-23.html, 6, 6",
        "30232, 11, 30232-23.html, 9, 9",
        "30232, 11, 30232-23.html, 11, 11",
        "30232, 10, 30232-22.html, 4, 6",
        "30232, 10, 30232-22.html, 5, 6",
        "30232, 10, 30232-22.html, 6, 6",
        "30232, 10, 30232-22.html, 7, 7",
        "30232, 10, 30232-22.html, 10, 10",
        "30702, 4, 30702-06.html, 4, 7",
        "30702, 4, 30702-06.html, 5, 7",
        "30702, 4, 30702-06.html, 6, 7",
        "30702, 4, 30702-06.html, 8, 8",
        "30702, 4, 30702-06.html, 11, 11"
    })
    void hint_shouldNeverTurnTheJournalBack(int npc, String link, String page, int step, int after) {
        play.startQuest(player, NAME, step);

        clickTwice(npc, link);

        assertThat(play.pagesOf(player)).containsExactly(page, page);
        assertThat(step()).isEqualTo(after);
        verify(player, times(step == after ? 0 : 1)).tell(new TutorialMarkShown(336));
    }

    @ParameterizedTest(name = "from the step {0}")
    @ValueSource(ints = {4, 5, 6, 7, 8})
    void level2_shouldCostSixCoins(int step) {
        play.startQuest(player, NAME, step);
        bag.with(CARD_3, 1);
        refuseWithOneMissing(COINS_FOR_LEVEL_2, "30232-13.html", 8);

        COINS_FOR_LEVEL_2.forEach(coin -> bag.with(coin, 1));
        clickTwice(SORINT, RAISE_MY_LEVEL);

        assertThat(bag.content()).isEqualTo(Map.of(CARD_2, 1L));
        assertThat(play.pagesOf(player)).endsWith("30232-16.html", "30232-14.html");
        assertThat(step()).isEqualTo(10);
    }

    @ParameterizedTest(name = "from the step {0}")
    @ValueSource(ints = {9, 10})
    void level1_shouldCostSixOtherCoins(int step) {
        play.startQuest(player, NAME, step);
        bag.with(CARD_2, 1);
        refuseWithOneMissing(COINS_FOR_LEVEL_1, "30232-14.html", 10);

        COINS_FOR_LEVEL_1.forEach(coin -> bag.with(coin, 1));
        clickTwice(SORINT, RAISE_MY_LEVEL);

        assertThat(bag.content()).isEqualTo(Map.of(CARD_1, 1L));
        assertThat(play.pagesOf(player)).endsWith("30232-17.html", "30232-15.html");
        assertThat(step()).isEqualTo(11);
    }

    private void refuseWithOneMissing(List<Integer> coins, String page, int stepAfter) {
        final Map<Integer, Long> card = bag.content();
        for (int missing : coins) {
            coins.stream().filter(coin -> coin != missing).forEach(coin -> bag.with(coin, 1));
            play.click(player, SORINT, RAISE_MY_LEVEL);

            assertThat(play.pagesOf(player)).last().isEqualTo(page);
            assertThat(step()).isEqualTo(stepAfter);
            assertThat(bag.content()).hasSize(card.size() + coins.size() - 1).containsAllEntriesOf(card);
            coins.forEach(coin -> bag.takeAll(player, coin));
        }
    }

    @ParameterizedTest(name = "the collector {0}")
    @CsvSource({
        "30078, 11",
        "30092, 11",
        "30847, 11",
        "30165, 9",
        "30200, 9",
        "30688, 9",
        "30183, 4",
        "30673, 4",
        "30696, 4"
    })
    void collector_shouldDealOnlyWithMembersOfTheirLevel(int npc, int firstStep) {
        play.talk(player, npc);
        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE);

        for (int coin = 3472; coin <= 3498; coin++) {
            bag.with(coin, 100);
        }
        final Map<Integer, Long> held = bag.content();
        for (int step = 1; step <= 11; step++) {
            final Player member = player(100 + step);
            play.startQuest(member, NAME, step);
            play.talk(member, npc);
            final String welcome = step < 4 ? NOTHING_HERE : npc + (step < firstStep ? "-54.html" : "-01.html");
            assertThat(play.pagesOf(member)).containsExactly(welcome);

            if (step < firstStep) {
                List.of("1", "5", "10", "6", "13", "16", "19").forEach(link -> play.click(member, npc, link));
                assertThat(play.pagesOf(member)).hasSize(1);
                assertThat(bag.content()).isEqualTo(held);
            }
        }
    }

    /** The NPC, the coin on the list, what it is, and its price for 1, for 5 and for 10. */
    @ParameterizedTest(name = "the coin {1} of the collector {0}")
    @CsvSource(textBlock = """
            30078, 1, 3477, 3474:5 3476:5, 3474:25 3476:25, 3474:50 3476:50
            30078, 2, 3493, 3492:5 3495:5, 3492:25 3495:25, 3492:50 3495:50
            30078, 3, 3481, 3484:5 3486:5, 3484:25 3486:25, 3484:50 3486:50
            30078, 4, 3496, 3492:10 3495:10, 3492:50 3495:50, 3492:100 3495:100
            30092, 1, 3477, 3474:5 3476:5, 3474:25 3476:25, 3474:50 3476:50
            30092, 2, 3493, 3492:5 3495:5, 3492:25 3495:25, 3492:50 3495:50
            30092, 3, 3481, 3484:5 3486:5, 3484:25 3486:25, 3484:50 3486:50
            30092, 4, 3487, 3484:10 3486:10, 3484:50 3486:50, 3484:100 3486:100
            30165, 1, 3486, 3483:5 3485:5, 3483:25 3485:25, 3483:50 3485:50
            30165, 2, 3492, 3491:5 3494:5, 3491:25 3494:25, 3491:50 3494:50
            30165, 3, 3495, 3491:5 3494:5, 3491:25 3494:25, 3491:50 3494:50
            30165, 4, 3479, 3473:10 3475:10, 3473:50 3475:50, 3473:100 3475:100
            30183, 1, 3485, 3482:10, 3482:50, 3482:100
            30183, 2, 3494, 3490:10, 3490:50, 3490:100
            30183, 3, 3473, 3472:10, 3472:50, 3472:100
            30183, 4, 3498, 3490:20, 3490:100, 3490:200
            30200, 1, 3484, 3483:5 3485:5, 3483:25 3485:25, 3483:50 3485:50
            30200, 2, 3474, 3473:5 3475:5, 3473:25 3475:25, 3473:50 3475:50
            30200, 3, 3492, 3491:5 3494:5, 3491:25 3494:25, 3491:50 3494:50
            30200, 4, 3497, 3491:10 3494:10, 3491:50 3494:50, 3491:100 3494:100
            30673, 1, 3483, 3482:10, 3482:50, 3482:100
            30673, 2, 3494, 3490:10, 3490:50, 3490:100
            30673, 3, 3475, 3472:10, 3472:50, 3472:100
            30673, 4, 3489, 3482:20, 3482:100, 3482:200
            30688, 1, 3484, 3483:5 3485:5, 3483:25 3485:25, 3483:50 3485:50
            30688, 2, 3476, 3473:5 3475:5, 3473:25 3475:25, 3473:50 3475:50
            30688, 3, 3495, 3491:5 3494:5, 3491:25 3494:25, 3491:50 3494:50
            30688, 4, 3488, 3483:10 3485:10, 3483:50 3485:50, 3483:100 3485:100
            30696, 1, 3483, 3482:10, 3482:50, 3482:100
            30696, 2, 3491, 3490:10, 3490:50, 3490:100
            30696, 3, 3473, 3472:10, 3472:50, 3472:100
            30696, 4, 3480, 3472:20, 3472:100, 3472:200
            30847, 1, 3477, 3474:5 3476:5, 3474:25 3476:25, 3474:50 3476:50
            30847, 2, 3493, 3492:5 3495:5, 3492:25 3495:25, 3492:50 3495:50
            30847, 3, 3481, 3484:5 3486:5, 3484:25 3486:25, 3484:50 3486:50
            30847, 4, 3478, 3474:10 3476:10, 3474:50 3476:50, 3474:100 3476:100
            """)
    void swap_shouldTakeTheWholePrice(int npc, String coin, int goods, String one, String five, String ten) {
        play.startQuest(player, NAME, 11);
        swap(npc, coin, goods, "10", one, 1);
        swap(npc, coin, goods, "11", five, 5);
        swap(npc, coin, goods, "12", ten, 10);
    }

    private void swap(int npc, String coin, int goods, String link, String price, long count) {
        askFor(npc, coin);
        play.click(player, npc, "5");
        assertThat(play.pagesOf(player))
                .endsWith(npc + "-01.html", npc + "-0" + (Integer.parseInt(coin) + 1) + ".html", npc + "-06.html");
        refuseOneCoinTooFew(npc, link, price, npc + "-10.html");

        hold(coinsOf(price));
        play.click(player, npc, link);
        assertThat(bag.content()).isEqualTo(Map.of(goods, count));
        hold(coinsOf(price));
        final Map<Integer, Long> held = bag.content();
        play.click(player, npc, link);

        assertThat(bag.content()).isEqualTo(held);
        assertThat(play.pagesOf(player)).endsWith(npc + "-07.html", npc + "-10.html");
        empty();
    }

    /** The NPC, the coin on the list, what it is, and the stake for 2, 3 and 4 tries. */
    @ParameterizedTest(name = "the coin {1} of the collector {0}")
    @CsvSource(textBlock = """
            30078, 1, 3477, 3474:4, 3474:8, 3474:9
            30078, 2, 3493, 3492:4, 3492:8, 3492:9
            30078, 3, 3481, 3484:4, 3484:8, 3484:9
            30078, 4, 3496, 3492:4 3495:4, 3492:8 3495:8, 3492:9 3495:9
            30092, 1, 3477, 3476:4, 3476:8, 3476:9
            30092, 2, 3493, 3495:4, 3495:8, 3495:9
            30092, 3, 3481, 3486:4, 3486:8, 3486:9
            30092, 4, 3487, 3484:4 3486:4, 3484:8 3486:8, 3484:9 3486:9
            30165, 1, 3486, 3485:3, 3485:7, 3485:9
            30165, 2, 3492, 3491:3, 3491:7, 3491:9
            30165, 3, 3495, 3494:3, 3494:7, 3494:9
            30165, 4, 3479, 3473:3 3475:3, 3473:7 3475:7, 3473:9 3475:9
            30183, 1, 3485, 3482:4, 3482:8, 3482:9
            30183, 2, 3494, 3490:4, 3490:8, 3490:9
            30183, 3, 3473, 3472:4, 3472:8, 3472:9
            30183, 4, 3498, 3490:8, 3490:16, 3490:18
            30200, 1, 3484, 3483:3, 3483:7, 3483:9
            30200, 2, 3474, 3473:3, 3473:7, 3473:9
            30200, 3, 3492, 3491:3, 3491:7, 3491:9
            30200, 4, 3497, 3491:3 3494:3, 3491:7 3494:7, 3491:9 3494:9
            30673, 1, 3483, 3482:4, 3482:8, 3482:9
            30673, 2, 3494, 3490:4, 3490:8, 3490:9
            30673, 3, 3475, 3472:4, 3472:8, 3472:9
            30673, 4, 3489, 3482:8, 3482:16, 3482:18
            30688, 1, 3484, 3485:3, 3485:7, 3485:9
            30688, 2, 3476, 3475:3, 3475:7, 3475:9
            30688, 3, 3495, 3494:3, 3494:7, 3494:9
            30688, 4, 3488, 3483:3 3485:3, 3483:7 3485:7, 3483:9 3485:9
            30696, 1, 3483, 3482:4, 3482:8, 3482:9
            30696, 2, 3491, 3490:4, 3490:8, 3490:9
            30696, 3, 3473, 3472:4, 3472:8, 3472:9
            30696, 4, 3480, 3472:8, 3472:16, 3472:18
            30847, 1, 3477, 3474:4, 3474:8, 3474:9
            30847, 2, 3493, 3492:4, 3492:8, 3492:9
            30847, 3, 3481, 3484:4, 3484:8, 3484:9
            30847, 4, 3478, 3474:4 3476:4, 3474:8 3476:8, 3474:9 3476:9
            """)
    void game_shouldTakeTheStakeOnce_andGiveTheCoinInTheLastTry(
            int npc, String coin, int prize, String two, String three, String four) {
        play.startQuest(player, NAME, 11);
        win(npc, coin, prize, "6", two, 2);
        win(npc, coin, prize, "7", three, 3);
        win(npc, coin, prize, "8", four, 4);
    }

    private void win(int npc, String coin, int prize, String link, String stake, int tries) {
        askFor(npc, coin);
        refuseOneCoinTooFew(npc, link, stake, npc + "-10.html");

        hold(coinsOf(stake));
        hold(coinsOf(stake));
        hide(1, 2, 3);
        clickTwice(npc, link);
        assertThat(bag.content()).isEqualTo(coinsOf(stake));
        assertThat(play.pagesOf(player)).endsWith(npc + "-11.html", npc + "-11.html");

        for (int wrong = 1; wrong < tries; wrong++) {
            guess(npc, 3, 1, 2);
            assertThat(play.pagesOf(player)).endsWith(npc + "-16.html", npc + "-17.html", npc + "-52.html");
        }
        assertThat(bag.content()).isEqualTo(coinsOf(stake));
        guess(npc, 1, 2, 3);
        play.click(player, npc, "21");
        play.click(player, npc, link);

        final Map<Integer, Long> held = new TreeMap<>(coinsOf(stake));
        held.put(prize, 1L);
        assertThat(bag.content()).isEqualTo(held);
        assertThat(play.pagesOf(player)).endsWith(npc + "-20.html", NOTHING_HERE, npc + "-10.html");
        empty();
    }

    /** The three hidden coins, 1 for gold, 2 for silver, 3 for blood, and the page that reveals them. */
    @ParameterizedTest(name = "hidden are {0} {1} {2}")
    @CsvSource(textBlock = """
            1, 1, 1, 23
            1, 2, 1, 24
            2, 1, 1, 25
            2, 2, 1, 26
            3, 3, 1, 27
            1, 3, 1, 28
            2, 3, 1, 29
            3, 1, 1, 30
            3, 2, 1, 31
            1, 1, 2, 32
            1, 2, 2, 33
            2, 1, 2, 34
            2, 2, 2, 35
            3, 3, 2, 36
            1, 3, 2, 37
            2, 3, 2, 38
            3, 1, 2, 39
            3, 2, 2, 40
            1, 1, 3, 41
            1, 2, 3, 42
            2, 1, 3, 43
            2, 2, 3, 44
            3, 3, 3, 45
            1, 3, 3, 46
            2, 3, 3, 47
            3, 1, 3, 48
            3, 2, 3, 49
            """)
    void lastWrongTry_shouldRevealTheCoins_andLoseTheStake(int first, int second, int third, String page) {
        beginAGameWithHagger(first, second, third);

        guess(HAGGER, first % 3 + 1, second % 3 + 1, third % 3 + 1);
        assertThat(play.pagesOf(player)).last().isEqualTo("30183-52.html");
        guess(HAGGER, first % 3 + 1, second % 3 + 1, third % 3 + 1);
        assertThat(play.pagesOf(player)).last().isEqualTo("30183-" + page + ".html");
        guess(HAGGER, first, second, third);
        play.talk(player, HAGGER);

        assertThat(play.pagesOf(player)).endsWith(NOTHING_HERE, NOTHING_HERE, NOTHING_HERE, "30183-01.html");
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "{0} {1} {2} for gold, silver, blood")
    @CsvSource({
        "2, 3, 1, 30183-52.html",
        "3, 1, 2, 30183-52.html",
        "1, 3, 2, 30183-50.html",
        "2, 2, 1, 30183-50.html",
        "3, 1, 3, 30183-50.html",
        "1, 2, 1, 30183-51.html",
        "1, 1, 3, 30183-51.html",
        "2, 2, 3, 30183-51.html"
    })
    void try_shouldTellHowManyAreRight(int first, int second, int third, String page) {
        beginAGameWithHagger(1, 2, 3);

        guess(HAGGER, first, second, third);
        play.click(player, HAGGER, "21");
        play.talk(player, HAGGER);
        assertThat(play.pagesOf(player)).endsWith(page, page, page);
        guess(HAGGER, 1, 2, 3);

        assertThat(play.pagesOf(player)).last().isEqualTo("30183-20.html");
        assertThat(bag.content()).isEqualTo(Map.of(GOLD_DRAKE, 1L));
    }

    @Test
    void firstTry_shouldWinAtOnce() {
        beginAGameWithHagger(3, 3, 1);

        guess(HAGGER, 3, 3, 1);

        assertThat(play.pagesOf(player)).endsWith("30183-16.html", "30183-19.html", "30183-20.html");
        assertThat(bag.content()).isEqualTo(Map.of(GOLD_DRAKE, 1L));
    }

    @ParameterizedTest(name = "with {1} tries")
    @CsvSource({"6, 2, 4", "7, 3, 8", "8, 4, 9"})
    void game_shouldEndWithTheLastTry_andTheNextOneCostsAnotherStake(String link, int tries, int stake) {
        play.startQuest(player, NAME, 4);
        bag.with(GOLD_WYVERN, 2L * stake);
        askFor(HAGGER, FIRST_COIN);
        hide(1, 1, 1);
        play.click(player, HAGGER, link);
        for (int wrong = 0; wrong < tries; wrong++) {
            assertThat(play.pagesOf(player)).last().isNotEqualTo("30183-23.html");
            guess(HAGGER, 2, 1, 1);
        }
        assertThat(play.pagesOf(player)).last().isEqualTo("30183-23.html");
        assertThat(bag.content()).isEqualTo(Map.of(GOLD_WYVERN, (long) stake));

        hide(2, 3, 2);
        askFor(HAGGER, FIRST_COIN);
        play.click(player, HAGGER, link);
        assertThat(play.pagesOf(player)).last().isEqualTo("30183-11.html");
        guess(HAGGER, 1, 1, 1);
        guess(HAGGER, 2, 3, 2);

        assertThat(play.pagesOf(player)).last().isEqualTo("30183-20.html");
        assertThat(bag.content()).isEqualTo(Map.of(GOLD_DRAKE, 1L));
    }

    /** Whatever the player clicks or closes, the question is the one they have to answer. */
    @Test
    void openGame_shouldAskTheSameQuestion_untilItIsAnswered() {
        beginAGameWithHagger(2, 3, 1);
        bag.with(GOLD_WYVERN, 100);

        keepsAsking("30183-11.html", "16", "21");
        play.click(player, HAGGER, "14");
        keepsAsking("30183-15.html", "13", "14", "15", "19", "21");
        play.click(player, HAGGER, "18");
        keepsAsking("30183-19.html", "13", "16", "17", "18");
        play.click(player, HAGGER, "19");

        assertThat(play.pagesOf(player)).last().isEqualTo("30183-20.html");
        assertThat(bag.content()).isEqualTo(Map.of(GOLD_WYVERN, 100L, GOLD_DRAKE, 1L));
    }

    private void keepsAsking(String page, String... answersOutOfTurn) {
        final int before = play.pagesOf(player).size();
        final List<String> links = List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "22");
        links.forEach(link -> play.click(player, HAGGER, link));
        List.of(answersOutOfTurn).forEach(link -> play.click(player, HAGGER, link));
        play.talk(player, HAGGER);

        assertThat(play.pagesOf(player).subList(before, before + links.size() + answersOutOfTurn.length + 1))
                .containsOnly(page);
        assertThat(bag.content()).isEqualTo(Map.of(GOLD_WYVERN, 100L));
    }

    @Test
    void game_shouldBeWithOneCollectorAtATime() {
        beginAGameWithHagger(1, 1, 1);
        bag.with(GOLD_WYVERN, 8);

        play.click(player, PAGE, "13");
        play.talk(player, PAGE);
        play.talk(player, HAGGER);
        assertThat(play.pagesOf(player)).endsWith(NOTHING_HERE, "30696-01.html", "30183-11.html");

        play.click(player, HAGGER, "14");
        askFor(PAGE, FIRST_COIN);
        play.click(player, PAGE, GAME_OF_TWO_TRIES);
        guess(HAGGER, 1, 1, 1);
        play.talk(player, HAGGER);
        assertThat(play.pagesOf(player))
                .endsWith("30696-11.html", NOTHING_HERE, NOTHING_HERE, NOTHING_HERE, "30183-01.html");
        guess(PAGE, 1, 1, 1);

        // A Gold Knight of Page.
        assertThat(bag.content()).isEqualTo(Map.of(GOLD_WYVERN, 4L, 3483, 1L));
    }

    @Test
    void deal_shouldNeedAChoice_afterTheLastTalk() {
        play.startQuest(player, NAME, 4);
        bag.with(GOLD_WYVERN, 100);

        askFor(HAGGER, FIRST_COIN);
        play.talk(player, HAGGER);
        play.click(player, HAGGER, "10");
        play.click(player, HAGGER, GAME_OF_TWO_TRIES);
        // On the list of Hagger only.
        play.click(player, HAGGER, FIRST_COIN);
        play.click(player, PAGE, "10");

        assertThat(bag.content()).isEqualTo(Map.of(GOLD_WYVERN, 100L));
        assertThat(play.pagesOf(player))
                .endsWith("30183-01.html", "30183-10.html", "30183-10.html", "30183-02.html", "30696-10.html");
    }

    @Test
    void rules_shouldLeadBackToTheList() {
        play.startQuest(player, NAME, 4);

        askFor(HAGGER, FIRST_COIN);
        play.click(player, HAGGER, "9");
        play.click(player, HAGGER, "22");

        assertThat(play.pagesOf(player)).endsWith("30183-02.html", "30183-53.html", "30183-01.html");
    }

    @Test
    void fullBag_shouldKeepTheCoins_andSayNothingMore() {
        play.startQuest(player, NAME, 4);
        bag.with(GOLD_WYVERN, 10);
        askFor(HAGGER, FIRST_COIN);
        doReturn(Exchanged.REFUSED).when(bag).exchange(any(), anyList(), anyList());

        play.click(player, HAGGER, "10");
        play.click(player, SORINT, "20");
        assertThat(play.pagesOf(player)).last().isEqualTo("30183-02.html");
        doCallRealMethod().when(bag).exchange(any(), anyList(), anyList());
        play.click(player, HAGGER, "10");

        assertThat(bag.content()).isEqualTo(Map.of(GOLD_DRAKE, 1L));
    }

    /** The link, the page with the thanks, the prize and its price. */
    @ParameterizedTest(name = "the prize {2}")
    @CsvSource(textBlock = """
            20, 30232-24a.html, 206, 3478:1 3486:13 3493:1
            21, 30232-24b.html, 233, 3477:1 3484:1 3487:1 3492:1
            22, 30232-24c.html, 303, 3474:2 3476:1 3481:1 3496:1
            23, 30232-24d.html, 132, 3477:1 3481:1 3493:1 3495:1
            24, 30232-24e.html, 2435, 3488:1
            25, 30232-24f.html, 472, 3492:1 3497:1
            26, 30232-24g.html, 2459, 3488:1
            27, 30232-24h.html, 2414, 3479:1 3484:1 3486:1
            28, 30232-24i.html, 852, 3475:2 3480:2 3483:3 3485:2
            29, 30232-24j.html, 855, 3475:5 3480:7 3483:5 3494:5
            30, 30232-24k.html, 886, 3475:4 3485:4 3489:5 3494:4
            31, 30232-24l.html, 916, 3475:3 3483:3 3491:3 3498:5
            """)
    void prize_shouldCostItsCoins(String link, String page, int prize, String price) {
        play.startQuest(player, NAME, 3);
        hold(coinsOf(price));
        play.click(player, SORINT, link);
        assertThat(play.pagesOf(player)).isEmpty();
        assertThat(bag.content()).isEqualTo(coinsOf(price));
        empty();
        bag.with(KALDIS, 1);
        play.talk(player, SORINT);
        empty();

        refuseOneCoinTooFew(SORINT, link, price, "30232-24.html");
        hold(coinsOf(price));
        clickTwice(SORINT, link);

        assertThat(bag.content()).isEqualTo(Map.of(prize, 1L));
        assertThat(play.pagesOf(player)).endsWith(page, "30232-24.html");
    }

    @Test
    void prizes_shouldBeShownToMembers() {
        play.startQuest(player, NAME, 4);

        List.of("3", "4", "7", "8", "9").forEach(link -> play.click(player, SORINT, link));
        assertThat(play.pagesOf(player))
                .containsExactly("30232-08.html", "30232-09.html", "30232-19.html", "30232-20.html", "30232-21.html");
        final List<String> pages = List.of(
                "30232-19.html",
                "30232-19a.html",
                "30232-19b.html",
                "30232-19c.html",
                "30232-19d.html",
                "30232-20.html",
                "30232-20a.html",
                "30232-20b.html",
                "30232-20c.html",
                "30232-20d.html",
                "30232-21.html",
                "30232-21a.html",
                "30232-21b.html",
                "30232-21c.html",
                "30232-21d.html");
        pages.forEach(page -> play.click(player, SORINT, page));

        assertThat(play.pagesOf(player)).endsWith(pages.toArray(String[]::new));
    }

    /** What a quest names as its items is taken when it ends: the coins belong to the player. */
    @Test
    void end_shouldTakeThePapersOnly() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(DIAGRAM, KALDIS, CARD_1, CARD_2, CARD_3);
    }

    @Test
    void member_shouldLeaveWithTheCoins_andMayBeginAnew() {
        when(player.getLevel()).thenReturn(40);
        beginAGameWithHagger(1, 1, 1);
        bag.with(CARD_3, 1).with(BLOOD_WEREWOLF, 7);

        play.click(player, SORINT, "6");
        clickTwice(SORINT, LEAVE);
        play.click(player, HAGGER, "13");
        play.talk(player, HAGGER);
        play.talk(player, SORINT);
        play.click(player, SORINT, "QUEST_ACCEPTED");

        assertThat(play.pagesOf(player))
                .endsWith("30232-18.html", "30232-18a.html", NOTHING_HERE, "30232-02.htm", "30232-05.htm");
        assertThat(step()).isEqualTo(1);
        play.click(player, BERNARD, "2");
        play.kill(player, HARIT_SHAMAN);
        play.talk(player, SORINT);
        play.talk(player, HAGGER);

        assertThat(play.pagesOf(player)).endsWith("30232-07.html", "30183-01.html");
        assertThat(bag.count(player, BLOOD_WEREWOLF)).isEqualTo(7);
    }

    @ParameterizedTest(name = "with the card {1} at the step {0}")
    @CsvSource({
        "5, 3814, 9, 30232-11.html",
        "6, 3814, 9, 30232-11.html",
        "7, 3814, 9, 30232-11.html",
        "5, 3813, 11, 30232-12.html",
        "7, 3813, 11, 30232-12.html"
    })
    void memberOfTheOldQuest_shouldKeepTheLevelOfTheCard(int step, int card, int after, String page) {
        play.startQuest(player, NAME, step);
        bag.with(card, 1);

        play.talk(player, SORINT);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(step()).isEqualTo(after);
        assertThat(bag.content()).isEqualTo(Map.of(card, 1L));
    }

    private void askFor(int npc, String coin) {
        play.talk(player, npc);
        play.click(player, npc, coin);
    }

    private void beginAGameWithHagger(int first, int second, int third) {
        play.startQuest(player, NAME, 4);
        bag.with(GOLD_WYVERN, STAKE_FOR_TWO_TRIES);
        hide(first, second, third);
        askFor(HAGGER, FIRST_COIN);
        play.click(player, HAGGER, GAME_OF_TWO_TRIES);
        assertThat(bag.content()).isEmpty();
    }

    /** Gold is 1, silver 2 and blood 3. */
    private void hide(int first, int second, int third) {
        when(random.nextInt(3)).thenReturn(first - 1, second - 1, third - 1);
    }

    private void guess(int npc, int first, int second, int third) {
        play.click(player, npc, String.valueOf(12 + first));
        play.click(player, npc, String.valueOf(15 + second));
        play.click(player, npc, String.valueOf(18 + third));
    }

    private void refuseOneCoinTooFew(int npc, String link, String price, String page) {
        for (int missing : coinsOf(price).keySet()) {
            final Map<Integer, Long> held = coinsOf(price);
            held.computeIfPresent(missing, (_, count) -> count == 1 ? null : count - 1);
            hold(held);
            play.click(player, npc, link);

            assertThat(play.pagesOf(player)).last().isEqualTo(page);
            assertThat(bag.content()).isEqualTo(held);
            empty();
        }
    }

    /** From "3472:5 3473:5". */
    private static Map<Integer, Long> coinsOf(String price) {
        final Map<Integer, Long> coins = new TreeMap<>();
        for (String part : price.split(" ")) {
            final String[] coin = part.split(":");
            coins.put(Integer.valueOf(coin[0]), Long.valueOf(coin[1]));
        }
        return coins;
    }

    private void hold(Map<Integer, Long> coins) {
        coins.forEach(bag::with);
    }

    private void empty() {
        bag.content().keySet().forEach(item -> bag.takeAll(player, item));
    }

    private void verifyCollected(Player member, int item, int times) {
        verify(bag, times(times))
                .collect(eq(member), any(), eq(item), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    private static void join(Player killer, List<Player> members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
