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
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanWarEndTest {
    private static final int CLAN = 268_439_110;
    private static final int ENEMY = 268_439_111;

    static Stream<Arguments> packets() {
        return Stream.of(
                Arguments.of(Named.of("cease-fire", new RequestStopPledgeWar()), false),
                Arguments.of(Named.of("cease-fire", new RequestStopPledgeWar()), true),
                Arguments.of(Named.of("surrender", new RequestSurrenderPledgeWar()), false),
                Arguments.of(Named.of("surrender", new RequestSurrenderPledgeWar()), true));
    }

    @ParameterizedTest(name = "{0}, a member in combat: {1}")
    @MethodSource("packets")
    void run_shouldEndTheWarAndShowIt_onlyWhenNoMemberIsInCombat(ClientPacket packet, boolean inCombat) {
        final Player leader = mock(Player.class);
        final Player fighter = mock(Player.class);
        final Player enemyFighter = mock(Player.class);
        final ClanMember member = mock(ClanMember.class);
        when(member.getPlayer()).thenReturn(fighter);
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(CLAN);
        when(clan.isAtWarWith(ENEMY)).thenReturn(true);
        when(clan.getMembers()).thenReturn(List.of(member));
        when(clan.getOnlineMembers(0)).thenReturn(List.of(fighter));
        final Clan enemy = mock(Clan.class);
        when(enemy.getId()).thenReturn(ENEMY);
        when(enemy.getOnlineMembers(0)).thenReturn(List.of(enemyFighter));
        when(leader.getClan()).thenReturn(clan);
        when(leader.hasAccess(ClanAccess.WAR_DECLARATION)).thenReturn(true);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClanByName("Wolves")).thenReturn(enemy);
        final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);
        when(stances.hasAttackStanceTask(fighter)).thenReturn(inCombat);
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(leader);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.admits(PacketLimit.CLAN_ACTION)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        final ByteBuf frame = Unpooled.buffer();
        frame.writeCharSequence("Wolves", StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class);
                MockedStatic<AttackStanceTaskManager> combat = mockStatic(AttackStanceTaskManager.class)) {
            table.when(ClanTable::getInstance).thenReturn(clans);
            combat.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
            WorldLoopExtension.runInPass(packet::run);
        }

        final int ends = inCombat ? 0 : 1;
        verify(clans, times(ends)).deleteClanWars(CLAN, ENEMY);
        verify(fighter, times(ends)).broadcastUserInfo();
        verify(enemyFighter, times(ends)).broadcastUserInfo();
    }
}
