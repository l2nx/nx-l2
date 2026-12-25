/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.StarStones;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class StarStonesTest {
    private static final int RED = 18_684;
    private static final int GATHERING = 932;

    private final Items items = mock(Items.class);
    private final Spawns spawns = mock(Spawns.class);

    @Test
    void gathering_shouldTakeTheStoneItIsAimedAt() {
        try (ScriptPlay play = new ScriptPlay(new StarStones(items, spawns))) {
            final Skill gathering = mock(Skill.class);
            when(gathering.getId()).thenReturn(GATHERING);
            final Player gatherer = play.player();
            final Attackable gathered = play.npc(RED);
            final Attackable other = play.npc(RED);

            play.castBeside(gatherer, other, gathered, gathering);

            verifyNoInteractions(items, spawns);

            play.cast(gatherer, gathered, gathering);

            verify(spawns).despawn(gathered);
        }
    }
}
