/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminKickTest {
    /** One pass that takes thousands out of the world would hold it up for many seconds. */
    @Test
    void kickNonGm_shouldEndTheConnectionsInTurns_andOnlyThenTakeTheCharactersOut() {
        final Player master = player(true);
        final List<Player> others = List.of(player(false), player(false));
        final List<ClientPort> clients =
                others.stream().map(other -> other.getClient().port()).toList();
        final IdManager ids = mock(IdManager.class);
        when(ids.findId(0)).thenReturn(Optional.empty());

        try (MockedStatic<World> world = mockStatic(World.class);
                MockedStatic<IdManager> idManager = mockStatic(IdManager.class);
                BusyMassWork crowd = new BusyMassWork()) {
            world.when(World::getPlayers).thenReturn(List.of(others.getFirst(), master, others.getLast()));
            idManager.when(IdManager::getInstance).thenReturn(ids);

            WorldLoopExtension.runInPass(() -> new AdminKick().onCommand("admin_kick_non_gm", master));

            for (Player other : others) {
                verify(other.getClient().port(), never()).emitAndClose(WorldLeft.INSTANCE);
            }

            crowd.end();
        }

        final InOrder order = inOrder(clients.getFirst(), clients.getLast(), others.getFirst(), others.getLast());
        order.verify(clients.getFirst()).emitAndClose(WorldLeft.INSTANCE);
        order.verify(clients.getLast()).emitAndClose(WorldLeft.INSTANCE);
        order.verify(others.getFirst()).deleteMe();
        order.verify(others.getLast()).deleteMe();
        verify(master, never()).deleteMe();
    }

    private static Player player(boolean gm) {
        final GameClient client = mock(GameClient.class);
        when(client.session()).thenReturn(mock(Session.class));
        when(client.port()).thenReturn(mock(ClientPort.class));
        final Player player = mock(Player.class);
        when(player.getClient()).thenReturn(client);
        when(player.clientView()).thenReturn(mock(ClientView.class));
        when(player.isOnline()).thenReturn(true);
        when(player.isGM()).thenReturn(gm);
        return player;
    }
}
