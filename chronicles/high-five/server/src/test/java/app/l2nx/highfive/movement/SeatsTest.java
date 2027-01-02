/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.movement.view.PostureChanged;
import app.l2nx.highfive.movement.view.SeatTaken;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SeatsTest {
    private static final int THRONE = 7;

    private final Player player = mock(Player.class);
    private final MockedStatic<Replication> replication = mockStatic(Replication.class);
    private final MockedStatic<DomainEvents> facts = mockStatic(DomainEvents.class);

    @BeforeEach
    void standInFrontOfTheThrone() {
        final StaticObject throne = mock(StaticObject.class);
        when(throne.getType()).thenReturn(1);
        when(throne.getId()).thenReturn(THRONE);
        when(player.getTarget()).thenReturn(throne);
        when(player.isInsideRadius2D(throne, StaticObject.INTERACTION_DISTANCE)).thenReturn(true);
        final PlayerAI ai = mock(PlayerAI.class);
        when(player.getAI()).thenReturn(ai);
    }

    @AfterEach
    void close() {
        facts.close();
        replication.close();
    }

    private void sitsDown() {
        WorldLoopExtension.runInPass(() -> Seats.sitOrStand(player));
    }

    private void nobodyIsToldOfASeat() {
        verify(player, never()).tell(any(SeatTaken.class));
        replication.verifyNoInteractions();
    }

    @Test
    void sitOrStand_shouldTellNobodyOfTheSeat_whileThePlayerCasts() {
        when(player.isCastingNow()).thenReturn(true);

        sitsDown();

        verify(player).tell(ServerText.CANNOT_SIT_WHILE_CASTING);
        nobodyIsToldOfASeat();
    }

    @Test
    void sitOrStand_shouldTellNobodyOfTheSeat_whenThePlayerIsImmobilized() {
        when(player.isImmobilized()).thenReturn(true);

        sitsDown();

        nobodyIsToldOfASeat();
        facts.verifyNoInteractions();
    }

    @Test
    void sitOrStand_shouldTellThePlayerOfTheSeatFirst_andTheOthersOnceItSits() {
        final SeatTaken taken = new SeatTaken(player.getObjectId(), THRONE);

        sitsDown();

        final InOrder order = inOrder(player, Replication.class);
        order.verify(player).tell(taken);
        order.verify(replication, () -> Replication.emit(eq(player), any(PostureChanged.class)), times(1));
        order.verify(replication, () -> Replication.emit(player, taken), times(1));
    }

    @Test
    void sitOrStand_shouldTellTheScriptsWhoSitsDown() {
        sitsDown();

        facts.verify(() -> DomainEvents.publish(new PlayerSatDown(player)));
    }

    /** Relax and Chameleon Rest begin so. */
    @Test
    void sitDown_shouldSeatAPlayerWhoCasts_whenItIsNotAskedForTheCast() {
        when(player.isCastingNow()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> Postures.sitDown(player, false));

        assertThat(WorldLoopExtension.callInPass(() -> Seats.isSitting(player))).isTrue();
    }
}
