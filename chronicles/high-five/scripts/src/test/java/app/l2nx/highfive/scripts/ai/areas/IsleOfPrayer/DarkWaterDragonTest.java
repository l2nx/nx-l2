/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.IsleOfPrayer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DarkWaterDragonTest {
    private static final int DRAGON = 22_267;
    private static final int KINDRED = 18_482;
    private static final int DOSE = 500;

    private final Death death = mock(Death.class);
    private final Drops drops = mock(Drops.class);
    private final Spawns spawns = mock(Spawns.class);

    @Test
    void dragon_shouldCallFiveShades_atTheFirstBlowAndOnceMoreAtHalfLife() {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable dragon = play.npc(DRAGON);
            when(dragon.getMaxHp()).thenReturn(1_000);
            when(dragon.getCurrentHp()).thenReturn(900.0);

            play.attack(player, dragon, false);
            play.attack(player, dragon, false);
            verifySpawned(5, id -> (id == 22_268) || (id == 22_269));

            when(dragon.getCurrentHp()).thenReturn(499.0);
            play.attack(player, dragon, false);
            play.attack(player, dragon, false);
            verifySpawned(10, id -> (id == 22_268) || (id == 22_269));
        }
    }

    @Test
    void kindred_shouldBePoisonedAndHunted_untilItIsRescued() {
        try (ScriptPlay play = play()) {
            final Attackable kindred = play.npc(KINDRED);
            final Npc detractor = play.npc(22_270);
            when(spawns.spawn(anyInt(), any())).thenReturn(detractor);

            play.spawn(kindred);
            verifySpawned(4, id -> (id == 22_270) || (id == 22_271));
            for (int second = 0; second < 119; second++) {
                play.pass(Duration.ofSeconds(1));
            }
            verify(death, times(39)).wound(kindred, DOSE, kindred);
            verifySpawned(12, id -> (id == 22_270) || (id == 22_271));
            verify(spawns, never()).despawn(kindred);

            play.pass(Duration.ofSeconds(1));
            verify(spawns).despawn(kindred);
        }
    }

    @Test
    void deadKindred_shouldBringNoReward() {
        try (ScriptPlay play = play()) {
            final Attackable kindred = play.npc(KINDRED);
            final Npc detractor = play.npc(22_270);
            when(spawns.spawn(anyInt(), any())).thenReturn(detractor);
            play.spawn(kindred);
            when(kindred.isDead()).thenReturn(true);

            play.pass(Duration.ofMinutes(2));

            verify(death, never()).wound(any(), anyDouble(), any());
            verify(drops, never()).dropAs(any(), any(), anyInt());
            verify(spawns, never()).despawn(kindred);
        }
    }

    private void verifySpawned(int count, IntPredicate kinds) {
        verify(spawns, times(count)).spawn(intThat(kinds::test), any());
    }

    private ScriptPlay play() {
        return new ScriptPlay(
                new DarkWaterDragon(death, drops, mock(NpcAi.class), spawns, ScriptPlay.timers()));
    }
}
