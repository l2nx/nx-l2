/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.SelMahumTrainingGrounds.SelMahumSquad;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SelMahumSquadTest {
    private static final int CHEF = 18_908;

    private final Death death = mock(Death.class);

    @Test
    void chef_shouldBeVulnerableAgain_whenHisEnemyHasLeftTheGame() {
        try (ScriptPlay play = new ScriptPlay(new SelMahumSquad(
                mock(Casting.class),
                death,
                mock(Drops.class),
                mock(Movements.class),
                mock(NpcAi.class),
                mock(Scenes.class),
                mock(ScriptEvents.class),
                mock(Spawns.class),
                mock(Speech.class),
                ScriptPlay.timers()))) {
            final Player enemy = play.player();
            final Attackable chef = play.npc(CHEF);
            WorldLoopExtension.runInPass(() -> {
                Lives.begin(enemy);
                Lives.begin(chef);
            });

            play.attack(enemy, chef, false);
            WorldLoopExtension.runInPass(() -> Lives.end(enemy));
            play.pass(Duration.ofMinutes(1));
            verify(death).prevent(chef);

            play.pass(Duration.ofMinutes(2));
            verify(death).allow(chef);
        }
    }
}
