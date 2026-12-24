/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.AbstractPlayerGroup;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import java.util.List;
import org.junit.jupiter.api.Test;

class PartiesTest {
    private final Parties parties = new Parties();
    private final Player player = mock(Player.class);
    private final Player leader = mock(Player.class);

    @Test
    void raidOf_shouldBeThePlayerAlone_whoLeadsThemselves() {
        assertThat(parties.raidOf(player)).containsExactly(player);
        assertThat(parties.leadsRaid(player)).isTrue();
    }

    @Test
    void raidOf_shouldBeTheParty() {
        final Party party = mock(Party.class);
        when(player.getParty()).thenReturn(party);
        holds(party, leader, player);

        assertThat(parties.raidOf(player)).containsExactly(leader, player);
        assertThat(parties.leadsRaid(player)).isFalse();
    }

    @Test
    void raidOf_shouldBeTheCommandChannel_whenThePartyIsInOne() {
        final Party party = mock(Party.class);
        final CommandChannel channel = mock(CommandChannel.class);
        when(player.getParty()).thenReturn(party);
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
        when(channel.isLeader(player)).thenReturn(true);
        holds(channel, player, leader);

        assertThat(parties.raidOf(player)).containsExactly(player, leader);
        assertThat(parties.leadsRaid(player)).isTrue();
    }

    @Test
    void partyOf_shouldBeTheParty_alsoWithinACommandChannel_orThePlayerAlone() {
        assertThat(parties.partyOf(player)).containsExactly(player);
        assertThat(parties.leadsParty(player)).isTrue();

        final Party party = mock(Party.class);
        when(player.getParty()).thenReturn(party);
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getMembers()).thenReturn(List.of(leader, player));

        assertThat(parties.partyOf(player)).containsExactly(leader, player);
        assertThat(parties.leadsParty(player)).isFalse();

        when(party.isLeader(player)).thenReturn(true);

        assertThat(parties.leadsParty(player)).isTrue();
    }

    private static void holds(AbstractPlayerGroup group, Player... members) {
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(group)
                .collectMembers(any());
    }
}
