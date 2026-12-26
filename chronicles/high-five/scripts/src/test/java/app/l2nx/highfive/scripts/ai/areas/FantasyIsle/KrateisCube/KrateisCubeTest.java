/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.FantasyIsle.KrateisCube;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KrateisCubeTest {
    private final KrateiCube cube = mock(KrateiCube.class);
    private ScriptPlay play;

    @BeforeEach
    void open() {
        play = new ScriptPlay(new KrateisCube(cube));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Nested
    class Kill {
        @ParameterizedTest(name = "monster {0}")
        @ValueSource(ints = {18_579, 18_600})
        void kill_shouldCountAMonsterForTheKiller(int monsterId) {
            final Player killer = play.player();

            play.kill(killer, monsterId);

            verify(cube).countMonster(killer);
        }

        @ParameterizedTest(name = "NPC {0}")
        @ValueSource(ints = {18_578, 18_601})
        void kill_shouldCountNothing_whenTheNpcIsNoMonsterOfTheCube(int npcId) {
            play.kill(play.player(), npcId);

            verify(cube, never()).countMonster(any());
        }
    }
}
