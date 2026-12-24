/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonArrivalTest {
    private final Location place = new Location(1, 2, 3);
    private final Player owner = mock(Player.class);
    private final Summon summon = mock(Summon.class);

    @BeforeEach
    void setUp() {
        when(owner.getSummon()).thenReturn(summon);
        when(owner.getLocation()).thenReturn(place);
        when(summon.getAI()).thenReturn(mock(SummonAI.class));
    }

    @Test
    void follow_shouldBringTheSummonAtOnce_withoutACrowd() {
        WorldLoopExtension.runInPass(() -> SummonArrival.follow(owner));

        verify(summon).teleToLocation(place, false);
        verify(summon).showSummoned();
    }

    @Test
    void follow_shouldBringTheSummonInItsTurn_whenACrowdArrives() {
        try (BusyMassWork others = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> SummonArrival.follow(owner));
            verify(summon, never()).teleToLocation(any(), anyBoolean());

            others.end();
        }

        verify(summon).teleToLocation(place, false);
    }

    @Test
    void follow_shouldLeaveTheSummonWhereItIs_whenItsOwnerIsSentOnBeforeItsTurn() {
        try (BusyMassWork others = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> SummonArrival.follow(owner));
            when(owner.isTeleporting()).thenReturn(true);

            others.end();
        }

        verify(summon, never()).teleToLocation(any(), anyBoolean());
    }
}
