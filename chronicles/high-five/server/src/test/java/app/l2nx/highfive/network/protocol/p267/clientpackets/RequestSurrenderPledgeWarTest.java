/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestSurrenderPledgeWarTest {
    private static final int CLAN = 268_439_050;
    private static final int ENEMY = 268_439_051;

    @ParameterizedTest(name = "may declare wars: {0}")
    @ValueSource(booleans = {true, false})
    void run_shouldEndTheWar_onlyForWhoMayDeclareOne(boolean allowed) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(CLAN);
        when(clan.isAtWarWith(ENEMY)).thenReturn(true);
        final Clan enemy = mock(Clan.class);
        when(enemy.getId()).thenReturn(ENEMY);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClanByName("Wolves")).thenReturn(enemy);
        final Player player = mock(Player.class);
        when(player.getClan()).thenReturn(clan);
        when(player.hasAccess(ClanAccess.WAR_DECLARATION)).thenReturn(allowed);
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(player);
        final ByteBuf frame = Unpooled.buffer();
        frame.writeCharSequence("Wolves", StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
        final RequestSurrenderPledgeWar packet = new RequestSurrenderPledgeWar();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class)) {
            table.when(ClanTable::getInstance).thenReturn(clans);
            WorldLoopExtension.runInPass(packet::run);
        }

        verify(clans, times(allowed ? 1 : 0)).deleteClanWars(CLAN, ENEMY);
    }
}
