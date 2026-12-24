/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.manor.view.ManorCastlesListed;
import app.l2nx.highfive.manor.view.ManorCastlesListed.Row;
import app.l2nx.highfive.mechanics.siege.Castle;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ListManorCastlesHandlerTest {
    @Test
    void handle_shouldListTheCastlesByTheirId() {
        final List<Castle> castles = List.of(castle(3), castle(1), castle(2));
        final CastleManager manager = mock(CastleManager.class);
        when(manager.getCastles()).thenReturn(castles);
        final Player player = mock(Player.class);
        final ClientPort port = mock(ClientPort.class);
        when(player.getPort()).thenReturn(port);

        try (MockedStatic<CastleManager> statics = mockStatic(CastleManager.class)) {
            statics.when(CastleManager::getInstance).thenReturn(manager);
            new ListManorCastlesHandler().handle(player, new ListManorCastles());
        }

        verify(port)
                .emit(new ManorCastlesListed(
                        List.of(new Row(1, "Castle 1"), new Row(2, "Castle 2"), new Row(3, "Castle 3"))));
    }

    private static Castle castle(int id) {
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(id);
        when(castle.getName()).thenReturn("Castle " + id);
        return castle;
    }
}
