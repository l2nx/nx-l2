/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** What the captain of an airship does goes to everybody around it. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AirShipLimitTest {
    private static final int STEER = 67;

    private final Player captain = mock(Player.class);
    private final AirShip ship = mock(AirShip.class);

    @BeforeEach
    void onBoard() {
        when(captain.isInAirShip()).thenReturn(true);
        when(captain.getAirShip()).thenReturn(ship);
        when(ship.isCaptain(captain)).thenReturn(true);
        when(ship.canBeControlled()).thenReturn(true);
        when(captain.getEffectList()).thenReturn(mock(EffectList.class));
    }

    @Test
    void moveToLocationAirShip_shouldLeaveTheShipOnItsWay_whenTheCaptainSteersTooFast() {
        Packets.sendOver(PacketLimit.DECK, captain, new MoveToLocationAirShip(), 1, 0, 0);

        verify(ship, never()).getAI();
        verify(captain).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void requestActionUse_shouldNotTakeTheHelm_whenThePlayerTakesItTooOften() {
        Packets.sendOver(PacketLimit.DECK, captain, new RequestActionUse(), STEER, 0, (byte) 0);

        verify(ship, never()).setCaptain(any());
        verify(captain).tell(ActionCancelled.INSTANCE);
    }
}
