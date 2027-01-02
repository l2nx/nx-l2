/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00135_TempleExecutor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00135_TempleExecutorTest {
    private static final String NAME = "Q00135_TempleExecutor";
    private static final int SHEGFIELD = 30068;
    private static final int PANO = 30078;
    private static final int ALEX = 30291;
    private static final int SONIN = 31773;
    private static final int COMMANDER = 21107;
    private static final int CARGO = 10328;
    private static final int CRYSTAL = 10329;
    private static final int MAP = 10330;
    private static final int LETTER_OF_SONIN = 10331;
    private static final int LETTER_OF_PANO = 10332;
    private static final int LETTER_OF_ALEX = 10333;
    private static final int BADGE = 10334;
    private static final int ADENA = 57;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00135_TempleExecutor(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"34, 30068-02.htm", "35, 30068-01.htm"})
    void shegfield_shouldAsk_fromLevel35(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, SHEGFIELD);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void errand_shouldBeReadPageByPage_untilTheHunt() {
        when(player.getLevel()).thenReturn(35);

        play.click(player, SHEGFIELD, "30068-03.htm");
        play.click(player, SHEGFIELD, "30068-04.html");
        play.talk(player, SHEGFIELD);
        play.talk(player, PANO);
        play.talk(player, SONIN);
        play.talk(player, ALEX);
        play.click(player, ALEX, "30291-02a.html");
        play.click(player, ALEX, "30291-04.html");
        play.click(player, ALEX, "30291-05.html");
        play.click(player, ALEX, "30291-06.html");
        play.talk(player, ALEX);
        play.click(player, ALEX, "30291-07.html");
        play.click(player, ALEX, "30291-07.html");
        play.talk(player, ALEX);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30068-03.htm",
                        "30068-04.html",
                        "30068-05.html",
                        "30078-02.html",
                        "31773-02.html",
                        "30291-02.html",
                        "30291-02a.html",
                        "30291-04.html",
                        "30291-05.html",
                        "30291-06.html",
                        "30291-03.html",
                        "30291-07.html",
                        "30291-08.html");
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void shegfield_shouldSendOn_whoHasClosedTheWindow() {
        startedAt(1);

        play.talk(player, SHEGFIELD);

        assertThat(play.pagesOf(player)).containsExactly("30068-04.html");
        assertThat(step()).isEqualTo(2);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"20781, 0.439", "21104, 0.439", "21105, 0.504", "21106, 0.423", "21107, 0.902"})
    void monster_shouldGiveEachTrophyInTurn_withItsChance(int monster, double chance) {
        startedAt(3);

        play.kill(player, monster);
        assertThat(bag.content()).isEqualTo(Map.of(CARGO, 1L));
        bag.with(CARGO, 9);
        play.kill(player, monster);
        assertThat(bag.content()).isEqualTo(Map.of(CARGO, 10L, CRYSTAL, 1L));
        bag.with(CRYSTAL, 9);
        play.kill(player, monster);
        assertThat(bag.content()).isEqualTo(Map.of(CARGO, 10L, CRYSTAL, 10L, MAP, 1L));

        assertThat(bag.chanceOf(CARGO)).isEqualTo(chance);
        assertThat(bag.chanceOf(CRYSTAL)).isEqualTo(chance);
        assertThat(bag.chanceOf(MAP)).isEqualTo(chance);
    }

    @ParameterizedTest(name = "without the last piece of {0}")
    @CsvSource({"10328", "10329", "10330"})
    void hunt_shouldEnd_onlyWithTheLastPieceOfAll(int missing) {
        startedAt(3);
        bag.with(CARGO, 10).with(CRYSTAL, 10).with(MAP, 10);
        bag.take(player, missing, 2);

        play.kill(player, COMMANDER);
        assertThat(step()).isEqualTo(3);
        play.kill(player, COMMANDER);
        play.kill(player, COMMANDER);

        assertThat(step()).isEqualTo(4);
        assertThat(bag.content()).isEqualTo(Map.of(CARGO, 10L, CRYSTAL, 10L, MAP, 10L));
    }

    @Test
    void monster_shouldGiveNothing_toAStranger_norAfterTheQuest() {
        play.kill(player, COMMANDER);
        play.finishQuest(player, NAME);
        play.kill(player, COMMANDER);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void trophies_shouldGoToThePartyMember_whoStillNeedsThem() {
        final Player killer = play.player();
        when(killer.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        play.startQuest(killer, NAME, 3);
        startedAt(3);
        List.of(CARGO, CRYSTAL, MAP).forEach(trophy -> doReturn(10L).when(bag).count(killer, trophy));

        for (int kill = 0; kill < 9; kill++) {
            play.kill(killer, COMMANDER);
        }

        assertThat(bag.content()).isEqualTo(Map.of(CARGO, 9L));
        assertThat(play.stepOf(killer, NAME)).isEqualTo(3);
    }

    @Test
    void credentials_shouldBeWrittenOnce_andLastByAlex() {
        startedAt(4);
        bag.with(CARGO, 10).with(CRYSTAL, 10).with(MAP, 10);

        play.talk(player, ALEX);
        play.talk(player, SONIN);
        play.talk(player, SONIN);
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 10L, MAP, 10L, LETTER_OF_SONIN, 1L));
        play.talk(player, ALEX);
        play.talk(player, PANO);
        play.talk(player, PANO);
        assertThat(bag.content()).isEqualTo(Map.of(MAP, 10L, LETTER_OF_SONIN, 1L, LETTER_OF_PANO, 1L));
        play.talk(player, SHEGFIELD);
        assertThat(step()).isEqualTo(4);
        play.talk(player, ALEX);
        play.talk(player, ALEX);

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_SONIN, 1L, LETTER_OF_PANO, 1L, LETTER_OF_ALEX, 1L));
        assertThat(step()).isEqualTo(5);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30291-09.html",
                        "31773-04.html",
                        "31773-05.html",
                        "30291-09.html",
                        "30078-04.html",
                        "30078-05.html",
                        "30068-06.html",
                        "30291-10.html",
                        "30291-11.html");
    }

    @ParameterizedTest(name = "{0} lost, {1} waits")
    @CsvSource({"10328, 31773, 31773-03.html", "10329, 30078, 30078-03.html", "10330, 30291, 30291-08.html"})
    void lostTrophy_shouldBeWonAgain_atTheNextStep(int trophy, int waiting, String page) {
        startedAt(4);
        bag.with(CARGO, 10).with(CRYSTAL, 10).with(MAP, 10);
        bag.take(player, trophy, 1);

        play.talk(player, waiting);
        assertThat(bag.count(player, trophy)).isEqualTo(9);
        play.kill(player, COMMANDER);
        play.kill(player, COMMANDER);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(bag.content()).isEqualTo(Map.of(CARGO, 10L, CRYSTAL, 10L, MAP, 10L));
        assertThat(step()).isEqualTo(4);
    }

    @Test
    void monster_shouldGiveNoMoreOfWhatIsHandedIn() {
        startedAt(4);
        bag.with(CARGO, 10).with(CRYSTAL, 10).with(MAP, 9);
        play.talk(player, SONIN);
        play.talk(player, PANO);

        play.kill(player, COMMANDER);
        play.kill(player, COMMANDER);

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_SONIN, 1L, LETTER_OF_PANO, 1L, MAP, 10L));
    }

    /** The old quest did not write down who was helped. */
    @Test
    void credentials_shouldBeWrittenAgain_forWhoCameWithTheOldQuest() {
        startedAt(5);

        play.talk(player, SONIN);
        play.talk(player, PANO);
        play.talk(player, ALEX);

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_SONIN, 1L, LETTER_OF_PANO, 1L, LETTER_OF_ALEX, 1L));
    }

    @ParameterizedTest(name = "the letter {0} of {1}")
    @CsvSource({"10331, 31773", "10332, 30078", "10333, 30291"})
    void lostCredentials_shouldBeWrittenAgain_untilShegfieldHasThem(int letter, int writer) {
        allCredentialsWritten();
        bag.takeAll(player, letter);

        play.talk(player, SHEGFIELD);
        play.click(player, SHEGFIELD, "30068-11.html");
        assertThat(play.pagesOf(player)).endsWith("30068-06.html", "noquest.htm");
        play.talk(player, writer);
        play.talk(player, writer);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_SONIN, 1L, LETTER_OF_PANO, 1L, LETTER_OF_ALEX, 1L));
        play.talk(player, SHEGFIELD);
        play.talk(player, writer);

        assertThat(play.pagesOf(player)).contains("30068-07.html");
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"40, 1", "41, 0", "60, 0"})
    void shegfield_shouldPayOnce_withExperienceUpToLevel40(int level, int experience) {
        when(player.getLevel()).thenReturn(level);
        startedAt(5);
        bag.with(LETTER_OF_SONIN, 1).with(LETTER_OF_PANO, 1).with(LETTER_OF_ALEX, 1);

        play.talk(player, SHEGFIELD);
        play.talk(player, SHEGFIELD);
        play.click(player, SHEGFIELD, "30068-09.html");
        play.click(player, SHEGFIELD, "30068-10.html");
        play.click(player, SHEGFIELD, "30068-11.html");
        play.click(player, SHEGFIELD, "30068-11.html");
        play.talk(player, SHEGFIELD);

        assertThat(bag.content()).isEqualTo(Map.of(BADGE, 1L, ADENA, 16_924L));
        verify(quests, times(experience)).rewardExperience(player, 30_000, 2_000);
        verify(quests, times(experience)).rewardExperience(any(), anyLong(), anyInt());
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30068-07.html",
                        "30068-08.html",
                        "30068-09.html",
                        "30068-10.html",
                        "30068-11.html",
                        "alreadycompleted.htm");
    }

    @Test
    void givingUp_shouldLeaveTheOfferOpen_andForgetWhoWasHelped() {
        when(player.getLevel()).thenReturn(35);
        startedAt(4);
        bag.with(CARGO, 10);
        play.talk(player, SONIN);
        bag.takeAll(player, LETTER_OF_SONIN);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).drop());

        play.talk(player, SHEGFIELD);
        play.click(player, SHEGFIELD, "30068-03.htm");
        goOnAt(4);
        play.talk(player, SONIN);

        assertThat(play.pagesOf(player))
                .containsExactly("31773-04.html", "30068-01.htm", "30068-03.htm", "31773-03.html");
        assertThat(bag.content()).isEmpty();
    }

    private void allCredentialsWritten() {
        startedAt(4);
        bag.with(CARGO, 10).with(CRYSTAL, 10).with(MAP, 10);
        play.talk(player, SONIN);
        play.talk(player, PANO);
        play.talk(player, ALEX);
        assertThat(step()).isEqualTo(5);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    /** With all that the quest has noted before. */
    private void goOnAt(int step) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).advanceQuietlyTo(step));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
