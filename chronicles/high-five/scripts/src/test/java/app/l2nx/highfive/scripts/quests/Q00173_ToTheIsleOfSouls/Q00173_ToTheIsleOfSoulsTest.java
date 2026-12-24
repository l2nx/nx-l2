/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00173_ToTheIsleOfSouls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00172_NewHorizons.Q00172_NewHorizons;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The record of the quest does not reach its start, which follows another quest. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00173_ToTheIsleOfSoulsTest {
    private static final int GALLADUCCI = 30097;
    private static final int GENTLER = 30094;
    private static final int MARK_OF_TRAVELER = 7570;
    private static final int SCROLL_OF_ESCAPE = 9716;

    private final Bag bag = new Bag().with(MARK_OF_TRAVELER, 1);
    private final Quests quests = spy(new Quests());

    @Test
    void galladucci_shouldSendTheKamaelHome() {
        newHorizonsIsBehind(true);
        try (ScriptPlay play = new ScriptPlay(new Q00173_ToTheIsleOfSouls(quests, bag))) {
            final Player player = play.player();
            when(player.getRace()).thenReturn(Race.KAMAEL);

            play.talk(player, GALLADUCCI);
            play.click(player, GALLADUCCI, "30097-03.htm");
            play.talk(player, GENTLER);
            play.click(player, GENTLER, "30094-02.html");
            play.talk(player, GALLADUCCI);
            play.click(player, GALLADUCCI, "30097-06.html");

            assertThat(play.pagesOf(player))
                    .containsExactly(
                            "30097-01.htm",
                            "30097-03.htm",
                            "30094-01.html",
                            "30094-02.html",
                            "30097-05.html",
                            "30097-06.html");
            // What the end of a quest takes goes past this bag.
            assertThat(bag.content()).containsEntry(SCROLL_OF_ESCAPE, 1L).doesNotContainKey(MARK_OF_TRAVELER);
        }
    }

    @Test
    void galladucci_shouldRefuse_whoHasNotDoneTheQuestBefore() {
        newHorizonsIsBehind(false);
        try (ScriptPlay play = new ScriptPlay(new Q00173_ToTheIsleOfSouls(quests, bag))) {
            final Player player = play.player();
            when(player.getRace()).thenReturn(Race.KAMAEL);

            play.talk(player, GALLADUCCI);
            play.click(player, GALLADUCCI, "30097-03.htm");

            assertThat(play.pagesOf(player)).containsExactly("30097-02.htm", "30097-02.htm");
        }
    }

    private void newHorizonsIsBehind(boolean behind) {
        final QuestProgress before = mock(QuestProgress.class);
        when(before.isCompleted()).thenReturn(behind);
        doReturn(before).when(quests).of(any(), eq(Q00172_NewHorizons.class));
    }
}
