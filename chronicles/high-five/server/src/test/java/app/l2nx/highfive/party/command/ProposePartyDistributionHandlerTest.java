/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.request.RequestingPlayers;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;

class ProposePartyDistributionHandlerTest {
    private final ProposePartyDistributionHandler handler = new ProposePartyDistributionHandler();
    private final Player player = mock(Player.class);
    private final Party party = mock(Party.class);

    @BeforeEach
    void inAParty() {
        when(player.getParty()).thenReturn(party);
        when(party.getDistributionType()).thenReturn(PartyDistributionType.RANDOM);
        RequestingPlayers.asksWithoutALimit(player);
    }

    @Test
    void handle_shouldAskTheParty_onlyForItsLeader() {
        handler.handle(player, new ProposePartyDistribution(PartyDistributionType.BY_TURN));
        verify(party, never()).requestLootChange(any());

        when(party.isLeader(player)).thenReturn(true);
        handler.handle(player, new ProposePartyDistribution(PartyDistributionType.BY_TURN));
        verify(party).requestLootChange(PartyDistributionType.BY_TURN);
    }

    @Test
    void handle_shouldTellTheLeader_whenItProposesTooFast() {
        when(party.isLeader(player)).thenReturn(true);
        RequestingPlayers.isOverTheLimit(player, PacketLimit.GROUP_CHANGE);

        handler.handle(player, new ProposePartyDistribution(PartyDistributionType.BY_TURN));

        verify(party, never()).requestLootChange(any());
        verify(player).tell(ServerText.DOING_THAT_TOO_FAST);
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(names = "RANDOM")
    void handle_shouldAskNobody_whenNothingWouldChange(PartyDistributionType distribution) {
        when(party.isLeader(player)).thenReturn(true);

        handler.handle(player, new ProposePartyDistribution(distribution));

        verify(party, never()).requestLootChange(any());
    }
}
