/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00902_ReclaimOurEra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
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
class Q00902_ReclaimOurEraTest {
    private static final String NAME = "Q00902_ReclaimOurEra";
    private static final int MATHIAS = 31340;
    private static final int SHADITH = 25309;
    private static final int STAKATO_CHIEF = 25667;
    private static final int ANAIS = 25701;
    private static final int COMPLETE = 5;
    private static final int SHATTERED_BONES = 21997;
    private static final int ANAIS_SCROLL = 21999;
    private static final int PROOF_OF_CHALLENGE = 21750;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00902_ReclaimOurEra(new Quests(), bag));

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "at step {0} the kill of {1} leads to step {2}")
    @CsvSource({
        "1, " + SHADITH + ", 1",
        "1, " + ANAIS + ", 1",
        "2, " + SHADITH + ", 5",
        "2, " + ANAIS + ", 2",
        "3, " + STAKATO_CHIEF + ", 5",
        "3, " + SHADITH + ", 3",
        "4, " + ANAIS + ", 5",
        "4, " + STAKATO_CHIEF + ", 4"
    })
    void kill_shouldCount_onlyForTheChosenTask(int step, int target, int stepAfter) {
        final Player player = play.player();
        play.startQuest(player, NAME, step);

        play.kill(player, target);

        assertThat(play.stepOf(player, NAME)).isEqualTo(stepAfter);
        assertThat(bag.content().isEmpty()).isEqualTo(step == stepAfter);
    }

    @Test
    void kill_shouldCountInAParty_forThoseWhoHaveChosenTheTask() {
        final Player killer = play.player();
        final Player withTheSame = play.player();
        final Player withAnother = play.player();
        play.startQuest(killer, NAME, 2);
        play.startQuest(withTheSame, NAME, 4);
        play.startQuest(withAnother, NAME, 3);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, withTheSame, withAnother)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        when(killer.isInParty()).thenReturn(true);

        play.kill(killer, ANAIS);

        assertThat(play.stepOf(killer, NAME)).isEqualTo(2);
        assertThat(play.stepOf(withTheSame, NAME)).isEqualTo(COMPLETE);
        assertThat(play.stepOf(withAnother, NAME)).isEqualTo(3);
    }

    /** As a player who took the quest before the choice counted. */
    @Test
    void mathias_shouldLetChoose_whoHasNotYet() {
        final Player player = play.player();
        play.startQuest(player, NAME, 1);

        play.talk(player, MATHIAS);
        play.click(player, MATHIAS, "31340-08.html");
        play.kill(player, ANAIS);

        assertThat(play.pagesOf(player)).containsExactly("31340-09.html", "31340-08.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(COMPLETE);
    }

    @ParameterizedTest(name = "the task {0} pays {2} proofs and {3} adena")
    @CsvSource({"2, " + SHADITH + ", 1, 134038", "3, " + STAKATO_CHIEF + ", 3, 210119", "4, " + ANAIS + ", 3, 348155"})
    void mathias_shouldPayForTheTaskThatIsDone(int task, int target, long proofs, long adena) {
        final Player player = play.player();
        play.startQuest(player, NAME, task);
        play.kill(player, target);
        bag.with(SHATTERED_BONES, 1).with(ANAIS_SCROLL, 1);

        play.talk(player, MATHIAS);

        assertThat(bag.count(player, PROOF_OF_CHALLENGE)).isEqualTo(proofs);
        assertThat(bag.count(player, Inventory.ADENA_ID)).isEqualTo(adena);
    }

    /** As a player who was done before the task was kept. */
    @Test
    void mathias_shouldPayForTheProof_whenTheTaskIsNotKnown() {
        final Player player = play.player();
        play.startQuest(player, NAME, COMPLETE);
        bag.with(ANAIS_SCROLL, 1);

        play.talk(player, MATHIAS);

        assertThat(bag.count(player, PROOF_OF_CHALLENGE)).isEqualTo(3);
    }

    /** To give the quest up helps before its end, not after it. */
    @Test
    void mathias_shouldGiveTheQuestOnceADay_alsoToWhoGivesItUp() {
        final Player player = play.player();
        when(player.getLevel()).thenReturn(80);
        play.startQuest(player, NAME, 4);
        play.kill(player, ANAIS);
        play.talk(player, MATHIAS);

        giveUp(player);
        play.talk(player, MATHIAS);
        play.click(player, MATHIAS, "31340-05.html");

        assertThat(play.pagesOf(player)).containsExactly("31340-14.html", "31340-02.htm");
    }

    private static void giveUp(Player player) {
        WorldLoopExtension.runInPass(() -> QuestLog.abandon(player, 902));
    }
}
