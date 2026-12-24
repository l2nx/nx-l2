/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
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
class InTurnsTest {
    private final Spawn first = mock(Spawn.class);
    private final Spawn second = mock(Spawn.class);
    private final List<Spawn> all = List.of(first, second);
    private final List<Spawn> brought = new ArrayList<>();
    private final InTurns turns = new InTurns();

    @Test
    void bring_shouldWaitForTheTurnOfEach() {
        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> turns.bring(all, brought::add));
            assertThat(brought).isEmpty();
            assertThat(WorldLoopExtension.callInPass(turns::isBringing)).isTrue();

            work.end();
        }

        assertThat(brought).containsExactly(first, second);
        assertThat(WorldLoopExtension.callInPass(turns::isBringing)).isFalse();
    }

    @Test
    void bring_shouldBringNobody_whenTheSiegeEndsBeforeTheirTurn() {
        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                turns.bring(all, brought::add);
                turns.sendAwaySpawned(all, _ -> {});
                assertThat(turns.isBringing()).isFalse();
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
                turns.bring(all, brought::add);
                turns.sendAwaySpawned(all, _ -> {});
                turns.bring(all, brought::add);
            });
            work.end();
        }

        assertThat(brought).containsExactly(first, second);
    }

    /** By the same spawn: the one who stands has to be gone before the next one comes, or that one would be sent away. */
    @Test
    void sendAwaySpawned_shouldTakeTheOldGuard_whenAnotherSiegeBeginsBeforeItsTurn() {
        final Npc old = mock(Npc.class);
        final Npc next = mock(Npc.class);
        when(first.getLastSpawn()).thenReturn(old);
        final List<Object> happened = new ArrayList<>();

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                turns.sendAwaySpawned(all, happened::add);
                turns.bring(all, spawn -> {
                    when(spawn.getLastSpawn()).thenReturn(next);
                    happened.add(spawn);
                });
            });
            work.end();
        }

        assertThat(happened).containsExactly(old, first, second);
    }

    @Test
    void sendAwaySpawned_shouldTakeWhoStands_andKeepWhoIsKilledFromComingBackAtOnce() {
        final Npc standing = mock(Npc.class);
        when(second.getLastSpawn()).thenReturn(standing);
        final List<Npc> sent = new ArrayList<>();

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> turns.sendAwaySpawned(all, sent::add));
            verify(first).stopRespawn();
            verify(second).stopRespawn();
            assertThat(sent).isEmpty();

            work.end();
        }

        assertThat(sent).containsExactly(standing);
    }

    /** Two levels of Hellbound one after the other: nobody of the first may be left standing. */
    @Test
    void sendAway_shouldTakeEverybody_whenAnotherListComesAtOnce() {
        final List<String> happened = new ArrayList<>();

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                turns.sendAway(List.of("a", "b"), one -> happened.add("away " + one));
                turns.bring(List.of("c"), one -> happened.add("came " + one));
            });
            work.end();
        }

        assertThat(happened).containsExactly("away a", "away b", "came c");
    }
}
