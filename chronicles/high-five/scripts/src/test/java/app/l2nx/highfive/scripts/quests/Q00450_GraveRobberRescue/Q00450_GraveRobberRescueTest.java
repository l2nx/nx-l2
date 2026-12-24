/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00450_GraveRobberRescue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00450_GraveRobberRescueTest {
    private static final int WARRIOR = 32651;
    private static final int WARRIOR_MON = 22741;
    private static final int EVIDENCE_OF_MIGRATION = 14876;

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final ScriptPlay play = new ScriptPlay(new Q00450_GraveRobberRescue(
            new Quests(),
            bag,
            spawns,
            mock(NpcAi.class),
            mock(Movements.class),
            mock(Speech.class),
            ScriptPlay.timers()));

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void savedWarrior_shouldGiveOneEvidence_andLeaveAfterThreeSeconds() {
        final Attackable monster = play.npc(WARRIOR_MON);
        when(spawns.spawnNear(anyInt(), any())).thenReturn(monster);
        final Player player = play.player();
        play.startQuest(player, "Q00450_GraveRobberRescue", 1);
        Attackable saved = null;
        while (bag.count(player, EVIDENCE_OF_MIGRATION) == 0) {
            saved = play.npc(WARRIOR);
            when(saved.getLocation()).thenReturn(new Location(1, 1, 0));
            play.talk(player, saved);
        }

        play.talk(player, saved);
        play.pass(Duration.ofSeconds(3));

        assertThat(bag.count(player, EVIDENCE_OF_MIGRATION)).isOne();
        verify(spawns).despawn(saved);
    }
}
