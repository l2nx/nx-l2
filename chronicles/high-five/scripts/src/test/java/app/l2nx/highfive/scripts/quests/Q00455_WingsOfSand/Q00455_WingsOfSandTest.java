/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00455_WingsOfSand;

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
class Q00455_WingsOfSandTest {
    private static final String NAME = "Q00455_WingsOfSand";
    private static final int EMERALD_HORN = 25718;
    private static final int LARGE_BABY_DRAGON = 17250;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00455_WingsOfSand(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void kill_shouldLeadOn_withEachTrophy() {
        play.startQuest(player, NAME, 1);

        play.kill(player, EMERALD_HORN);
        final int afterTheFirst = play.stepOf(player, NAME);
        play.kill(player, EMERALD_HORN);

        assertThat(afterTheFirst).isEqualTo(2);
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
        assertThat(bag.content()).isEqualTo(Map.of(LARGE_BABY_DRAGON, 2L));
    }

    @Test
    void kill_shouldGiveNothing_onceTheQuestIsDoneForToday() {
        play.finishQuest(player, NAME);

        play.kill(player, EMERALD_HORN);

        assertThat(bag.content()).isEmpty();
    }
}
