/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class DecideSiegeDefenderHandlerTest {
    private static final int CASTLE = 3;
    private static final int LORDS = 7;
    private static final int DEFENDERS = 8;

    private final Player lord = mock(Player.class);
    private final Castle castle = mock(Castle.class);
    private final Siege siege = mock(Siege.class);
    private final Clan defenders = mock(Clan.class);

    @BeforeEach
    void aClanWaitsForTheLord() {
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(lord.getClient()).thenReturn(client);
        when(lord.getClanId()).thenReturn(LORDS);
        when(lord.isClanLeader()).thenReturn(true);
        when(castle.getOwnerId()).thenReturn(LORDS);
        when(castle.getSiege()).thenReturn(siege);
        when(defenders.getId()).thenReturn(DEFENDERS);
        when(siege.checkIsDefenderWaiting(defenders)).thenReturn(true);
    }

    private void decide(boolean opened, boolean approved) {
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(CASTLE)).thenReturn(castle);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(DEFENDERS)).thenReturn(defenders);
        try (MockedStatic<CastleManager> managers = mockStatic(CastleManager.class);
                MockedStatic<ClanTable> tables = mockStatic(ClanTable.class);
                MockedStatic<NpcServices> services = mockStatic(NpcServices.class)) {
            managers.when(CastleManager::getInstance).thenReturn(castles);
            tables.when(ClanTable::getInstance).thenReturn(clans);
            services.when(() -> NpcServices.admits(eq(lord), eq(NpcService.SIEGE_REGISTRATION), any()))
                    .thenReturn(opened);
            new DecideSiegeDefenderHandler().handle(lord, new DecideSiegeDefender(CASTLE, DEFENDERS, approved));
        }
    }

    @Test
    void handle_shouldApproveOrSendAway_theClanThatWaits() {
        decide(true, true);
        verify(siege).approveSiegeDefenderClan(DEFENDERS);

        decide(true, false);
        verify(siege).removeSiegeClan(DEFENDERS);
    }

    @Test
    void handle_shouldChangeNothing_whenNoMessengerOpenedTheList_orTheLordOfTheCastleIsAnother() {
        decide(false, true);
        when(lord.isClanLeader()).thenReturn(false);
        decide(true, true);
        when(lord.isClanLeader()).thenReturn(true);
        when(castle.getOwnerId()).thenReturn(LORDS + 100);
        decide(true, true);

        verify(siege, never()).approveSiegeDefenderClan(anyInt());
    }

    @Test
    void handle_shouldChangeNothing_onceTheRegistrationIsOver() {
        when(siege.isRegistrationOver()).thenReturn(true);

        decide(true, false);

        verify(siege, never()).removeSiegeClan(anyInt());
    }
}
