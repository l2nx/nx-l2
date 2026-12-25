/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00125_TheNameOfEvil1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00125_TheNameOfEvil1Test {
    private static final String NAME = "Q00125_TheNameOfEvil1";
    private static final String QUEST_BEFORE = "Q00124_MeetingTheElroki";
    private static final int MUSHIKA = 32114;
    private static final int KARAKAWEI = 32117;
    private static final int BALU_KAIMU = 32120;
    private static final int CHUTA_KAIMU = 32121;
    private static final int CLAW = 8779;
    private static final int BONE = 8780;
    private static final int EPITAPH = 8781;
    private static final int FRAGMENT = 8782;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private MockedStatic<Replication> replication;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00125_TheNameOfEvil1(quests, bag));
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(124, QUEST_BEFORE)));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}, the quest before completed: {1}")
    @CsvSource({"75, true, 32114-01a.htm", "76, false, 32114-01b.htm", "76, true, 32114-01.htm"})
    void mushika_shouldAskWhoHasMetTheElroki_fromLevel76(int level, boolean completed, String page) {
        when(player.getLevel()).thenReturn(level);
        if (completed) {
            play.finishQuest(player, QUEST_BEFORE);
        }

        play.talk(player, MUSHIKA);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the dinosaur {0}")
    @CsvSource({
        "22200, 8779, 0.661",
        "22201, 8779, 0.330",
        "22202, 8779, 0.661",
        "22219, 8779, 0.327",
        "22224, 8779, 0.327",
        "22203, 8780, 0.651",
        "22204, 8780, 0.326",
        "22205, 8780, 0.651",
        "22220, 8780, 0.319",
        "22225, 8780, 0.319"
    })
    void dinosaur_shouldGiveItsTrophy_withItsChance_upToTwo(int dinosaur, int trophy, double chance) {
        startedAt(3);

        play.kill(player, dinosaur);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        play.kill(player, dinosaur);
        play.kill(player, dinosaur);

        assertThat(bag.content()).isEqualTo(Map.of(trophy, 2L));
        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void trophy_shouldGoToThePartyMemberWhoStillNeedsIt() {
        startedAt(3);
        final Player killer = play.player();
        when(killer.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        play.startQuest(killer, NAME, 3);
        doReturn(2L).when(bag).count(killer, CLAW);

        for (int kill = 0; kill < 10; kill++) {
            play.kill(killer, 22200);
            bag.takeAll(player, CLAW);
        }

        verify(bag, times(10))
                .collect(eq(player), any(), eq(CLAW), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(killer), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    @ParameterizedTest(name = "one of the item {0} is missing")
    @CsvSource({"8779, 22200", "8780, 22203"})
    void ritual_shouldNeedBothTrophies_andTheHuntGoesOnForALostOne(int missing, int dinosaur) {
        startedAt(3);
        bag.with(CLAW, 2).with(BONE, 2);
        bag.take(player, missing, 1);

        play.kill(player, dinosaur);
        assertThat(step()).isEqualTo(4);
        play.talk(player, KARAKAWEI);
        bag.take(player, missing, 1);
        play.talk(player, KARAKAWEI);
        play.click(player, KARAKAWEI, "32117-15.html");
        assertThat(step()).isEqualTo(4);
        assertThat(bag.count(player, missing)).isEqualTo(1);
        play.kill(player, dinosaur);
        play.talk(player, KARAKAWEI);
        play.click(player, KARAKAWEI, "32117-15.html");
        play.click(player, KARAKAWEI, "32117-15.html");

        assertThat(play.pagesOf(player))
                .containsExactly("32117-11.html", "32117-10.html", "noquest.htm", "32117-11.html", "32117-15.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(5);
    }

    @ParameterizedTest(name = "the pillar {0}, the wrong letter {3}")
    @CsvSource({
        "32119, 5, T_One E_One P_One U_One, 0",
        "32119, 5, T_One E_One P_One U_One, 1",
        "32119, 5, T_One E_One P_One U_One, 2",
        "32119, 5, T_One E_One P_One U_One, 3",
        "32120, 6, T_Two O_Two O2_Two N_Two, 0",
        "32120, 6, T_Two O_Two O2_Two N_Two, 1",
        "32120, 6, T_Two O_Two O2_Two N_Two, 2",
        "32120, 6, T_Two O_Two O2_Two N_Two, 3",
        "32121, 7, W_Three A_Three G_Three U_Three, 0",
        "32121, 7, W_Three A_Three G_Three U_Three, 1",
        "32121, 7, W_Three A_Three G_Three U_Three, 2",
        "32121, 7, W_Three A_Three G_Three U_Three, 3"
    })
    void pillar_shouldWakeUp_whenAllLettersOfItsWordAreRight(int pillar, int step, String word, int wrong) {
        startedAt(step);
        final String[] letters = word.split(" ");
        final String page = pillar + "-0";

        play.talk(player, pillar);
        for (int place = 0; place < letters.length; place++) {
            play.click(player, pillar, place == wrong ? page + (place + 4) + ".html" : letters[place]);
        }
        play.talk(player, pillar);
        for (String letter : letters) {
            play.click(player, pillar, letter);
        }
        play.talk(player, pillar);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        page + "2.html",
                        page + "4.html",
                        page + "5.html",
                        page + "6.html",
                        page + "7.html",
                        page + "2.html",
                        page + "4.html",
                        page + "5.html",
                        page + "6.html",
                        page + "8.html",
                        page + "9.html");
        assertThat(step()).isEqualTo(step);
    }

    @Test
    void chutaKaimu_shouldRememberHowFarTheTalkHasCome() {
        startedAt(7);

        play.click(player, CHUTA_KAIMU, "32121-11.html");
        play.talk(player, CHUTA_KAIMU);
        play.click(player, CHUTA_KAIMU, "32121-16.html");
        play.talk(player, CHUTA_KAIMU);

        assertThat(play.pagesOf(player))
                .containsExactly("32121-11.html", "32121-19.html", "32121-16.html", "32121-20.html");
    }

    @Test
    void fragment_shouldBecomeTheEpitaph_andMushikaPaysForIt() {
        startedAt(1);

        play.click(player, MUSHIKA, "32114-08.html");
        play.click(player, MUSHIKA, "32114-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENT, 1L));
        startedAt(7);
        bag.takeAll(player, FRAGMENT);
        play.click(player, CHUTA_KAIMU, "32121-18.html");
        assertThat(step()).isEqualTo(7);
        play.talk(player, MUSHIKA);
        play.talk(player, MUSHIKA);
        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENT, 1L));
        play.click(player, CHUTA_KAIMU, "32121-18.html");
        play.click(player, CHUTA_KAIMU, "32121-18.html");
        assertThat(bag.content()).isEqualTo(Map.of(EPITAPH, 1L));
        bag.takeAll(player, EPITAPH);
        play.talk(player, MUSHIKA);
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        play.talk(player, CHUTA_KAIMU);
        play.talk(player, MUSHIKA);
        play.talk(player, MUSHIKA);

        verify(quests).rewardExperience(player, 859_195, 86_603);
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> player.getQuestState(NAME).isCompleted()))
                .isTrue();
        assertThat(play.pagesOf(player))
                .startsWith(
                        "32114-08.html",
                        "noquest.htm",
                        "32114-11.html",
                        "32114-11.html",
                        "32121-18.html",
                        "noquest.htm",
                        "32121-21.html",
                        "32114-12.html");
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {1, 5})
    void baluKaimu_shouldSleep_untilUluKaimuHasSpoken(int step) {
        startedAt(step);

        play.talk(player, BALU_KAIMU);
        play.click(player, BALU_KAIMU, "T_Two");

        assertThat(play.pagesOf(player)).containsExactly("32120-01.html");
    }

    @Test
    void baluKaimu_shouldSendOn_whoHasSpokenToAllPillars() {
        startedAt(8);

        play.talk(player, BALU_KAIMU);

        assertThat(play.pagesOf(player)).containsExactly("32120-18.html");
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
