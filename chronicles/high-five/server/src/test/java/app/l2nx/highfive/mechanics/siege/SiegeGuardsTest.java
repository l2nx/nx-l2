/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeGuardsTest {
    private final Spawn first = mock(Spawn.class);
    private final Spawn second = mock(Spawn.class);
    private final List<Spawn> all = List.of(first, second);
    private final List<Spawn> brought = new ArrayList<>();
    private final SiegeGuards guards = new SiegeGuards();

    @Test
    void bring_shouldWaitForTheTurnOfEach() {
        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> guards.bring(all, brought::add));
            assertThat(brought).isEmpty();

            work.end();
        }

        assertThat(brought).containsExactly(first, second);
    }

    @Test
    void bring_shouldBringNobody_whenTheSiegeEndsBeforeTheirTurn() {
        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                guards.bring(all, brought::add);
                guards.sendAway(all, _ -> {});
            });
            work.end();
        }

        assertThat(brought).isEmpty();
    }

    /** The guards of a fort are the same ones in every siege. */
    @Test
    void bring_shouldBringEachOnce_whenAnotherSiegeBeginsBeforeTheirTurn() {
        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                guards.bring(all, brought::add);
                guards.sendAway(all, _ -> {});
                guards.bring(all, brought::add);
            });
            work.end();
        }

        assertThat(brought).containsExactly(first, second);
    }

    /** By the same spawn: the one who stands has to be gone before the next one comes, or that one would be sent away. */
    @Test
    void sendAway_shouldTakeTheOldGuard_whenAnotherSiegeBeginsBeforeItsTurn() {
        final Npc old = mock(Npc.class);
        final Npc next = mock(Npc.class);
        when(first.getLastSpawn()).thenReturn(old);
        final List<Object> happened = new ArrayList<>();

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                guards.sendAway(all, happened::add);
                guards.bring(all, spawn -> {
                    when(spawn.getLastSpawn()).thenReturn(next);
                    happened.add(spawn);
                });
            });
            work.end();
        }

        assertThat(happened).containsExactly(old, first, second);
    }

    @Test
    void sendAway_shouldTakeWhoStands_andKeepWhoIsKilledFromComingBackAtOnce() {
        final Npc standing = mock(Npc.class);
        when(second.getLastSpawn()).thenReturn(standing);
        final List<Npc> sent = new ArrayList<>();

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> guards.sendAway(all, sent::add));
            verify(first).stopRespawn();
            verify(second).stopRespawn();
            assertThat(sent).isEmpty();

            work.end();
        }

        assertThat(sent).containsExactly(standing);
    }
}
