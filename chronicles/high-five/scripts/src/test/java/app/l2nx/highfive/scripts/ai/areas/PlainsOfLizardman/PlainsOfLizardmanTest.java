/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.PlainsOfLizardman;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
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
class PlainsOfLizardmanTest {
    private static final int FANTASY_MUSHROOM = 18_864;
    private static final int RAINBOW_FROG = 18_866;
    private static final int SPIRIT = 18_919;
    private static final int EXPLOSION = 6_427;
    private static final int GIFT_OF_THE_FROG = 6_429;

    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Spawns spawns = mock(Spawns.class);

    @Test
    void mushroom_shouldBurstOnce_fourSecondsAfterTheFirstBlow() {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable mushroom = play.npc(FANTASY_MUSHROOM);

            play.attack(player, mushroom, false);
            play.pass(Duration.ofSeconds(2));
            play.attack(player, mushroom, false);
            verify(death).prevent(mushroom);
            verify(death, never()).kill(any(), any());

            play.pass(Duration.ofSeconds(4));
            verify(casting, times(1)).cast(eq(mushroom), argThat(skill -> skill.getSkillId() == EXPLOSION));
            verify(death, times(1)).kill(eq(mushroom), any());
        }
    }

    @Test
    void frog_shouldDie_andASpiritBringItsGiftForSixSeconds() {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable frog = play.npc(RAINBOW_FROG);
            final Npc spirit = play.npc(SPIRIT);
            when(spawns.spawn(eq(SPIRIT), any(), anyInt())).thenReturn(spirit);

            play.attack(player, frog, false);

            verify(death).kill(frog, player);
            verify(casting).cast(eq(spirit), eq(player), argThat(skill -> skill.getSkillId() == GIFT_OF_THE_FROG));
            play.pass(Duration.ofSeconds(5));
            verify(spawns, never()).despawn(spirit);
            play.pass(Duration.ofSeconds(1));
            verify(spawns).despawn(spirit);
        }
    }

    private ScriptPlay play() {
        return new ScriptPlay(new PlainsOfLizardman(
                casting,
                death,
                mock(Movements.class),
                mock(Neighbours.class),
                mock(NpcAi.class),
                spawns,
                ScriptPlay.timers()));
    }
}
