/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.actions.click;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.combat.Hostility;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NpcClickTest {
    /** Its client walked up to a hundred units before the NPC, and its player stood where it was. */
    @ParameterizedTest(name = "{0} units away: told to stop {1} before the NPC")
    @CsvSource({"30, 100", "100, 100", "100.2, 101", "174.3, 175", "249, 249"})
    void onAction_shouldOnlyTurnThePlayer_howeverFarTheNpcIs(double away, int told) {
        final ClientPort port = mock(ClientPort.class);
        final Player player = mock(Player.class);
        final Npc npc = mock(Npc.class);
        when(npc.asNpc()).thenReturn(npc);
        when(npc.canTarget(player)).thenReturn(true);
        when(npc.canInteract(player)).thenReturn(true);
        when(player.getTarget()).thenReturn(npc);
        when(player.getPort()).thenReturn(port);
        when(player.calculateDistance3D(npc)).thenReturn(away);

        try (MockedStatic<Hostility> hostility = mockStatic(Hostility.class)) {
            hostility.when(() -> Hostility.attacksOnClick(player, npc)).thenReturn(false);
            WorldLoopExtension.runInPass(() -> new NpcClick().onAction(player, npc, true));
        }

        final ArgumentCaptor<MovementStarted> turn = ArgumentCaptor.forClass(MovementStarted.class);
        verify(port).emit(turn.capture());
        assertThat(turn.getValue().destination())
                .isInstanceOfSatisfying(
                        Destination.Target.class,
                        npcAhead -> assertThat(npcAhead.distance()).isEqualTo(told));
    }
}
