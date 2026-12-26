/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.combat.CreatureDied;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KrateiCubeTest {
    private final Player dead = WorldTestObjects.player(1);
    private final Player winner = WorldTestObjects.player(2);
    private final KrateiArena arena = mock(KrateiArena.class);

    @Nested
    class On {
        @Test
        void on_shouldGiveThePointsToTheMaster_whenASummonKillsAPlayerOfTheArena() {
            final Summon summon = mock(Summon.class);
            when(summon.isPlayable()).thenReturn(true);
            when(summon.controller()).thenReturn(winner);

            WorldLoopExtension.runInPass(() -> {
                KrateiCube.enter(dead, arena);
                KrateiCube.enter(winner, arena);
                new KrateiCube().on(new CreatureDied(dead, summon));
            });

            verify(arena).setRespawnTask(dead);
            verify(arena).addPoints(winner, true);
        }

        @Test
        void on_shouldOnlyReviveThePlayer_whenNobodyKilledIt() {
            WorldLoopExtension.runInPass(() -> {
                KrateiCube.enter(dead, arena);
                new KrateiCube().on(new CreatureDied(dead, null));
            });

            verify(arena).setRespawnTask(dead);
            verify(arena, never()).addPoints(any(), anyBoolean());
        }

        @Test
        void on_shouldDoNothing_whenThePlayerIsNotInAnArena() {
            WorldLoopExtension.runInPass(() -> {
                KrateiCube.enter(winner, arena);
                new KrateiCube().on(new CreatureDied(dead, winner));
            });

            verify(arena, never()).setRespawnTask(any());
            verify(arena, never()).addPoints(any(), anyBoolean());
        }
    }

    @Nested
    class CountMonster {
        @Test
        void countMonster_shouldCountOneMonsterInTheArenaOfTheKiller() {
            WorldLoopExtension.runInPass(() -> {
                KrateiCube.enter(winner, arena);
                new KrateiCube().countMonster(winner);
            });

            verify(arena).addPoints(winner, false);
        }

        @Test
        void countMonster_shouldCountNothing_whenTheKillerIsNotInAnArena() {
            WorldLoopExtension.runInPass(() -> {
                KrateiCube.enter(dead, arena);
                new KrateiCube().countMonster(winner);
            });

            verify(arena, never()).addPoints(any(), anyBoolean());
        }
    }
}
