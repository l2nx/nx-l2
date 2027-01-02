/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.BeastFarm.Tunatun;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00020_BringUpWithLove.Q00020_BringUpWithLove;
import java.util.Map;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TunatunTest {
    private static final int TUNATUN = 31537;
    private static final int WHIP = 15473;
    private static final String BRING_UP_WITH_LOVE = "Q00020_BringUpWithLove";

    private final Quests quests = new Quests();
    private final Bag bag = new Bag();

    @ParameterizedTest(name = "at level {0}, the quest {1}: {2}")
    @CsvSource({
        "81, never begun, 31537-02.html, false",
        "81, begun, 31537-03.html, true",
        "81, completed, 31537-03.html, true",
        "82, never begun, 31537-03.html, true"
    })
    void tunatun_shouldGiveAWhip_toWhoIsOldEnoughOrHasHadTheQuest(int level, String quest, String page, boolean given) {
        try (ScriptPlay play = new ScriptPlay(new Tunatun(quests, bag))) {
            WorldLoopExtension.runInPass(() -> ScriptPlay.register(new Q00020_BringUpWithLove(quests, bag)));
            final Player player = play.player();
            when(player.getLevel()).thenReturn(level);
            switch (quest) {
                case "begun" -> play.startQuest(player, BRING_UP_WITH_LOVE, 1);
                case "completed" -> play.finishQuest(player, BRING_UP_WITH_LOVE);
                default -> {}
            }

            play.click(player, TUNATUN, "Whip");

            assertThat(play.pagesOf(player)).containsExactly(page);
            assertThat(bag.content()).isEqualTo(given ? Map.of(WHIP, 1L) : Map.of());
        }
    }
}
