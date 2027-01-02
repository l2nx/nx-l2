/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FightersTest {
    private final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);
    private final MockedStatic<AttackStanceTaskManager> manager = mockStatic(AttackStanceTaskManager.class);
    private final Player first = mock(Player.class);
    private final Player second = mock(Player.class);
    private final List<Player> visited = new ArrayList<>();

    @BeforeEach
    void fight() {
        manager.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
        when(stances.getPlayers()).thenReturn(List.of(first, second));
        when(stances.hasAttackStanceTask(first)).thenReturn(true);
        when(stances.hasAttackStanceTask(second)).thenReturn(true);
    }

    @AfterEach
    void close() {
        manager.close();
    }

    @Test
    void visitPlayers_shouldTakeThemInTurns_andPassOverWhoseFightIsOver() {
        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> new Fighters().visitPlayers(visited::add));
            assertThat(visited).isEmpty();
            when(stances.hasAttackStanceTask(second)).thenReturn(false);

            work.end();
        }

        assertThat(visited).containsExactly(first);
    }

    @Test
    void visitPlayers_shouldGoOn_whenAVisitFails() {
        WorldLoopExtension.runInPass(() -> new Fighters().visitPlayers(player -> {
            visited.add(player);
            throw new IllegalStateException("The first visit fails");
        }));

        assertThat(visited).containsExactly(first, second);
    }
}
