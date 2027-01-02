/*
 * SPDX-FileCopyrightText: 2027 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestsTest {
    private static final String LEFT_OUT = "Q00421_LittleWingsBigAdventure";

    @Test
    void byName_shouldNameTheQuest_whenNoScriptHasDefinedIt() {
        WorldLoopExtension.runInPass(() -> {
            new Quests().defineAbandonable(LEFT_OUT, 421);
            final Quests quests = new Quests();
            final Player player = mock(Player.class);

            assertThatThrownBy(() -> quests.byName(player, LEFT_OUT)).hasMessageContaining(LEFT_OUT);
        });
    }
}
