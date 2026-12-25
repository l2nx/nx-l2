/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.PrisonGuards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PrisonGuardsTest {
    private static final int GUARD = 18_368;
    private static final int RACE = 5_239;
    private static final int PETRIFICATION = 4_578;

    private final Casting casting = mock(Casting.class);

    @ParameterizedTest(name = "in the race: {0}")
    @ValueSource(booleans = {true, false})
    void guard_shouldChaseWhoRaces_andPetrifyWhoeverElseStrikesIt(boolean racing) {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            when(player.isAffectedBySkill(RACE)).thenReturn(racing);
            final Attackable guard = play.npc(GUARD);
            when(guard.getSpawn()).thenReturn(mock(Spawn.class));

            assertThat(play.attacksOnSight(guard, player)).isEqualTo(racing);

            play.attack(player, guard, false);
            verify(casting, times(racing ? 0 : 1))
                    .cast(eq(guard), eq(player), argThat(skill -> skill.getSkillId() == PETRIFICATION));
        }
    }

    private ScriptPlay play() {
        return new ScriptPlay(new PrisonGuards(
                casting,
                mock(Death.class),
                mock(Items.class),
                mock(Movements.class),
                mock(NpcAi.class),
                mock(Speech.class),
                ScriptPlay.timers()));
    }
}
