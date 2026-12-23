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
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.request.RequestingPlayers;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChangePartyLeaderHandlerTest {
    private final ChangePartyLeaderHandler handler = new ChangePartyLeaderHandler();
    private final Player leader = mock(Player.class);
    private final Player next = mock(Player.class);
    private final Party party = mock(Party.class);

    @BeforeEach
    void leadsAParty() {
        when(leader.getParty()).thenReturn(party);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getPlayerByName("Bob")).thenReturn(next);
    }

    @Test
    void handle_shouldMakeTheMemberTheLeader() {
        RequestingPlayers.asksWithoutALimit(leader);

        handler.handle(leader, new ChangePartyLeader("Bob"));

        verify(party).setLeader(next);
    }

    /** Everybody in the party gets its whole window again. */
    @Test
    void handle_shouldTellTheLeader_whenItChangesTooFast() {
        RequestingPlayers.isOverTheLimit(leader, PacketLimit.GROUP_CHANGE);

        handler.handle(leader, new ChangePartyLeader("Bob"));

        verify(party, never()).setLeader(any());
        verify(leader).tell(ServerText.DOING_THAT_TOO_FAST);
    }
}
