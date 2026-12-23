/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.party.view.ChannelPartyShown;
import app.l2nx.highfive.party.view.ChannelPartyView;
import app.l2nx.highfive.party.view.ChannelShown;

/** What the windows of a command channel show. */
public final class ChannelWindows {
    private ChannelWindows() {}

    public static ChannelShown channel(CommandChannel channel) {
        return new ChannelShown(
                channel.getLeader().getName(),
                channel.getMemberCount(),
                channel.getParties().stream().map(ChannelWindows::party).toList());
    }

    public static ChannelPartyView party(Party party) {
        final Player leader = party.getLeader();
        return new ChannelPartyView(leader.getName(), leader.getObjectId(), party.getMemberCount());
    }

    public static ChannelPartyShown members(Party party) {
        return new ChannelPartyShown(party.getMembers().stream()
                .map(member -> new ChannelPartyShown.Member(
                        member.getName(),
                        member.getObjectId(),
                        member.getPlayerClass().getId()))
                .toList());
    }
}
