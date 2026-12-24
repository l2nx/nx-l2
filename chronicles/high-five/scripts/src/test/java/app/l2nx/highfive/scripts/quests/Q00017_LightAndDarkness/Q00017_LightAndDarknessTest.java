/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00017_LightAndDarkness;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00017_LightAndDarknessTest {
    private static final String NAME = "Q00017_LightAndDarkness";
    private static final int HIERARCH = 31517;
    private static final int BLOOD_OF_SAINT = 7168;

    @ParameterizedTest(name = "with {1} of the blood at step {0}: {2}")
    @CsvSource({
        "1, 4, 31517-04.html, true",
        "1, 3, 31517-05.html, false",
        "4, 1, 31517-04.html, true",
        "4, 0, 31517-05.html, false"
    })
    void hierarch_shouldCastOutWhoHasLostTheBlood(int step, int blood, String page, boolean onTheQuest) {
        final Quests quests = new Quests();
        final Bag bag = blood == 0 ? new Bag() : new Bag().with(BLOOD_OF_SAINT, blood);
        try (ScriptPlay play = new ScriptPlay(new Q00017_LightAndDarkness(quests, bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, step);

            play.talk(player, HIERARCH);

            assertThat(play.pagesOf(player)).containsExactly(page);
            assertThat(WorldLoopExtension.<Boolean>callInPass(() ->
                            quests.of(player, Q00017_LightAndDarkness.class).isStarted()))
                    .isEqualTo(onTheQuest);
        }
    }
}
