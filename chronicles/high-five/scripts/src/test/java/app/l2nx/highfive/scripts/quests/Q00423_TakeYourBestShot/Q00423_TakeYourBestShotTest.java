/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00423_TakeYourBestShot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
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
class Q00423_TakeYourBestShotTest {
    private static final String NAME = "Q00423_TakeYourBestShot";
    private static final String QUEST_BEFORE = "Q00249_PoisonedPlainsOfTheLizardmen";
    private static final int BATRACOS = 32740;
    private static final int JOHNNY = 32744;
    private static final int TANTA_GUARD = 18862;
    private static final int PASS = 15496;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00423_TakeYourBestShot(quests, bag));
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(249, QUEST_BEFORE)));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the quest before completed: {1}, passes: {2}")
    @CsvSource({
        "81, true, 0, 32744-00.htm",
        "82, false, 0, 32744-00.htm",
        "82, true, 1, 32744-07.htm",
        "82, true, 0, 32744-01.htm"
    })
    void johnny_shouldSendTheExperienced_whoHaveNoPassYet(int level, boolean completed, int passes, String page) {
        when(player.getLevel()).thenReturn(level);
        if (completed) {
            play.finishQuest(player, QUEST_BEFORE);
        }
        if (passes > 0) {
            bag.with(PASS, passes);
        }

        play.talk(player, JOHNNY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void pass_shouldCostADefeatedGuard_eachTime() {
        when(player.getLevel()).thenReturn(82);
        play.finishQuest(player, QUEST_BEFORE);

        takeThePass();
        play.talk(player, BATRACOS);
        assertThat(bag.content()).isEqualTo(Map.of(PASS, 1L));
        bag.takeAll(player, PASS);
        play.talk(player, BATRACOS);
        assertThat(bag.content()).isEmpty();
        takeThePass();

        assertThat(bag.content()).isEqualTo(Map.of(PASS, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32744-04.htm",
                        "32740-02.html",
                        "32740-04.html",
                        "32740-05.html",
                        "32740-00.html",
                        "32744-04.htm",
                        "32740-02.html",
                        "32740-04.html");
    }

    @ParameterizedTest(name = "in the room of Ugoros: {0}")
    @CsvSource({"true, 32740-ugoros.html", "false, 32740.html"})
    void batracos_shouldLeadOutOfTheRoomOfUgoros(boolean inside, String page) {
        final Attackable batracos = play.npc(BATRACOS);
        when(batracos.isInsideRadius2D(96782, 85918, 0, 100)).thenReturn(inside);

        play.firstTalk(player, batracos);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void batracos_shouldTellOfHisPeople_withoutTheQuest() {
        play.click(player, BATRACOS, "32740-01.html");
        play.click(player, BATRACOS, "32740.html");

        assertThat(play.pagesOf(player)).containsExactly("32740-01.html", "32740.html");
    }

    private void takeThePass() {
        play.click(player, JOHNNY, "32744-04.htm");
        play.talk(player, BATRACOS);
        play.kill(player, TANTA_GUARD);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        play.talk(player, BATRACOS);
    }
}
