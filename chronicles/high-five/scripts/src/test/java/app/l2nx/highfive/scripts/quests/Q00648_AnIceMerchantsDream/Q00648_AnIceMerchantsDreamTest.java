/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00648_AnIceMerchantsDream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00648_AnIceMerchantsDreamTest {
    private static final String NAME = "Q00648_AnIceMerchantsDream";
    private static final String TRUTH = "Q00115_TheOtherSideOfTruth";
    private static final int RAFFORTY = 32020;
    private static final int ICE_SHELF = 32023;
    private static final int HEMOCYTE = 8057;
    private static final int SILVER = 8077;
    private static final int BLACK = 8078;
    private static final int ADENA = 57;
    private static final int PANTHERA = 22084;
    private static final String CHISEL = "32023-05.html";
    private static final String SCRAPER = "32023-06.html";
    private static final String KNIFE = "REPLY4";
    private static final String FILE = "REPLY5";
    private static final String DONE = "32023-07.html";
    private static final String SPOILT = "32023-08.html";

    private final Bag bag = new Bag();
    private final RandomGenerator random = mock(RandomGenerator.class);
    private final ScriptPlay play = new ScriptPlay(new Q00648_AnIceMerchantsDream(new Quests(), bag));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(115, TRUTH)));
        when(player.getLevel()).thenReturn(53);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "22080, 0.285, 0.048",
        "22081, 0.443,",
        "22082, 0.510,",
        "22083, 0.477, 0.049",
        "22084, 0.477, 0.049",
        "22085, 0.420, 0.043",
        "22086, 0.490, 0.050",
        "22087, 0.787, 0.081",
        "22088, 0.480, 0.049",
        "22089, 0.550, 0.056",
        "22090, 0.570, 0.058",
        "22091, 0.623,",
        "22092, 0.623,",
        "22093, 0.910, 0.093",
        "22094, 0.553, 0.057",
        "22095, 0.593, 0.061",
        "22096, 0.593, 0.061",
        "22097, 0.693, 0.071",
        "22098, 0.717, 0.074"
    })
    void monster_shouldHaveCrystalsAndHemocytes_withItsChances(int monster, double crystal, Double hemocyte) {
        play.finishQuest(player, TRUTH);
        play.startQuest(player, NAME, 2);

        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(bag.chanceOf(SILVER)).isEqualTo(crystal);
        assertThat(bag.chanceOf(HEMOCYTE)).isEqualTo(hemocyte);
        assertThat(bag.content()).isEqualTo(hemocyte == null ? Map.of(SILVER, 2L) : Map.of(SILVER, 2L, HEMOCYTE, 2L));
    }

    @Test
    void rafforty_shouldAskForHemocytes_onlyWhoKnowsTheTruth() {
        play.talk(player, RAFFORTY);
        play.click(player, RAFFORTY, "ACCEPT");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        play.kill(player, PANTHERA);
        assertThat(bag.content()).isEqualTo(Map.of(SILVER, 1L));

        play.finishQuest(player, TRUTH);
        play.talk(player, RAFFORTY);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        play.kill(player, PANTHERA);

        assertThat(play.pagesOf(player)).containsExactly("32020-03.htm", "32020-04.htm", "32020-13.html");
        assertThat(bag.content()).isEqualTo(Map.of(SILVER, 2L, HEMOCYTE, 1L));
    }

    @Test
    void whoKnowsTheTruth_shouldSaveHemocytesFromTheStart() {
        play.finishQuest(player, TRUTH);

        play.talk(player, RAFFORTY);
        play.click(player, RAFFORTY, "ACCEPT");
        play.kill(player, PANTHERA);

        assertThat(play.pagesOf(player)).containsExactly("32020-02.htm", "32020-05.htm");
        assertThat(bag.content()).isEqualTo(Map.of(SILVER, 1L, HEMOCYTE, 1L));
    }

    /** The old quest led there who had not learned the truth. */
    @Test
    void monster_shouldKeepItsHemocytes_fromWhoDoesNotKnowTheTruth() {
        play.startQuest(player, NAME, 2);

        play.kill(player, PANTHERA);

        assertThat(bag.content()).isEqualTo(Map.of(SILVER, 1L));
    }

    @Test
    void crystal_shouldGoToThePartyMemberOnTheQuest_whenAnotherOneKills() {
        final Player killer = play.player();
        when(killer.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        play.startQuest(player, NAME, 1);

        play.kill(killer, PANTHERA);

        assertThat(bag.content()).isEqualTo(Map.of(SILVER, 1L));
    }

    @Test
    void whoIsTiredOfTheWork_shouldBeWelcomeAgain() {
        play.startQuest(player, NAME, 1);

        play.click(player, RAFFORTY, "QUIT");
        play.click(player, RAFFORTY, "32020-23.html");
        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly("32020-22.html", "32020-23.html", "32020-03.htm");
    }

    @Test
    void rafforty_shouldRefuse_belowLevel53() {
        when(player.getLevel()).thenReturn(52);

        play.talk(player, RAFFORTY);
        play.click(player, RAFFORTY, "ACCEPT");

        assertThat(play.pagesOf(player)).containsExactly("32020-01.htm", "32020-01.htm");
    }

    @Test
    void rafforty_shouldBuyAllCrystalsOnce() {
        play.startQuest(player, NAME, 1);
        bag.with(SILVER, 3).with(BLACK, 2);

        play.click(player, RAFFORTY, "REWARD");
        play.click(player, RAFFORTY, "REWARD");

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, (3 * 300L) + (2 * 1200L)));
        assertThat(play.pagesOf(player)).containsExactly("32020-17.html", "32020-18.html");
    }

    @Test
    void whoIsInTheMiddleOfTheTruth_shouldGetThePagesForIt() {
        play.startQuest(player, TRUTH, 3);
        play.startQuest(player, NAME, 1);
        bag.with(SILVER, 1);

        play.click(player, RAFFORTY, "ASK");
        play.click(player, RAFFORTY, "LATER");
        play.click(player, RAFFORTY, "REWARD");
        play.click(player, RAFFORTY, "QUIT");
        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player))
                .containsExactly("32020-14.html", "32020-19.html", "32020-16.html", "32020-21.html", "32020-03.htm");
    }

    @ParameterizedTest(name = "{0} and {1}, drawn {2}")
    @CsvSource({
        CHISEL + ", " + KNIFE + ", 0, " + DONE,
        SCRAPER + ", " + FILE + ", 0, " + DONE,
        CHISEL + ", " + FILE + ", 1, " + SPOILT,
        SCRAPER + ", " + KNIFE + ", 3, " + SPOILT
    })
    void shelf_shouldMakeOneBlackCrystalOfOneSilver_inOneOfFourWorks(
            String first, String second, int draw, String page) {
        play.startQuest(player, NAME, 1);
        bag.with(SILVER, 3);
        when(random.nextInt(anyInt())).thenReturn(1);
        when(random.nextInt(4)).thenReturn(draw);

        play.talk(player, ICE_SHELF);
        play.click(player, ICE_SHELF, "32023-04.html");
        play.click(player, ICE_SHELF, first);
        play.click(player, ICE_SHELF, first);
        finish(second);
        finish(second);

        assertThat(play.pagesOf(player))
                .containsExactly("32023-03.html", "32023-04.html", first, first, page, "noquest.htm");
        assertThat(bag.content()).isEqualTo(page.equals(DONE) ? Map.of(SILVER, 2L, BLACK, 1L) : Map.of(SILVER, 2L));
    }

    @Test
    void shelf_shouldFinishOnlyWhatIsInWork() {
        play.startQuest(player, NAME, 1);
        bag.with(SILVER, 1);
        play.click(player, ICE_SHELF, "32023-04.html");

        finish(KNIFE);
        finish(FILE);

        assertThat(bag.content()).isEqualTo(Map.of(SILVER, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32023-04.html", "noquest.htm", "noquest.htm");
    }

    @Test
    void shelf_shouldKeepTheWork_ofWhoClosedTheWindow() {
        play.startQuest(player, NAME, 1);
        bag.with(SILVER, 1);
        play.click(player, ICE_SHELF, CHISEL);

        play.talk(player, ICE_SHELF);
        finish(KNIFE);
        play.talk(player, ICE_SHELF);

        assertThat(play.pagesOf(player)).containsExactly(CHISEL, "32023-09.html", DONE, "32023-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(BLACK, 1L));
    }

    @Test
    void shelf_shouldNotSpeakToAStranger_ofTheCrystals() {
        play.talk(player, ICE_SHELF);

        assertThat(play.pagesOf(player)).containsExactly("32023-01.html");
    }

    private void finish(String tool) {
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.click(player, ICE_SHELF, tool);
        }
    }
}
