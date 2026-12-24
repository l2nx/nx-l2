/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00214_TrialOfTheScholar;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00214_TrialOfTheScholarTest {
    private static final String NAME = "Q00214_TrialOfTheScholar";
    private static final int SYLVAIN = 30070;
    private static final int CRONOS = 30610;
    private static final int CASIAN = 30612;
    private static final String PROMISE_OF_THE_CRYSTAL = "30070-02.html";
    private static final String PROMISE_OF_THE_SCRIPTURES = "30610-10.html";
    private static final int HIGH_PRIESTS_SIGIL = 2689;
    private static final int SYLVAINS_LETTER = 2692;
    private static final int LUCILLAS_HANDBAG = 2682;
    private static final int SCRIPTURE_CHAPTER_1 = 2706;
    private static final int POITANS_NOTES = 2711;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00214_TrialOfTheScholar(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void sylvain_shouldBeginHisPartAgain_withWhoHasLostWhatIsNeeded() {
        play.startQuest(player, NAME, 7);

        play.talk(player, SYLVAIN);
        play.click(player, SYLVAIN, PROMISE_OF_THE_CRYSTAL);

        assertThat(play.pagesOf(player)).containsExactly("30070-01.html", PROMISE_OF_THE_CRYSTAL);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        assertThat(bag.content()).isEqualTo(Map.of(HIGH_PRIESTS_SIGIL, 1L, SYLVAINS_LETTER, 1L));
    }

    @Test
    void sylvain_shouldNotBeginAgain_withWhoCanGoOn() {
        bag.with(LUCILLAS_HANDBAG, 1);
        play.startQuest(player, NAME, 7);

        play.talk(player, SYLVAIN);
        play.click(player, SYLVAIN, PROMISE_OF_THE_CRYSTAL);

        assertThat(play.pagesOf(player)).containsExactly("30070-03.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(7);
    }

    @Test
    void cronos_shouldBeginHisPartAgain_withWhoHasLostTheFirstChapter() {
        play.startQuest(player, NAME, 27);

        play.click(player, SYLVAIN, PROMISE_OF_THE_CRYSTAL);
        play.talk(player, CRONOS);
        play.click(player, CRONOS, PROMISE_OF_THE_SCRIPTURES);

        assertThat(play.pagesOf(player)).containsExactly("30610-01.html", PROMISE_OF_THE_SCRIPTURES);
        assertThat(play.stepOf(player, NAME)).isEqualTo(20);
    }

    @Test
    void casian_shouldSendForTheOtherChapters() {
        bag.with(POITANS_NOTES, 1).with(SCRIPTURE_CHAPTER_1, 1);
        play.startQuest(player, NAME, 26);

        play.talk(player, CASIAN);

        assertThat(play.pagesOf(player)).containsExactly("30612-01.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(27);
    }
}
