/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The leader of a command channel gets the room of the channel first: the client of High Five has no other button for it.
 * The next one is a room of the party.
 */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OpenPartyRoomHandler implements ContextCommandHandler<Player, OpenPartyRoom> {
    private final MatchingRooms rooms;
    private final ChannelRooms channelRooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, OpenPartyRoom command) {
        final Party party = player.getParty();
        final boolean ofChannel = channelRooms.mayOpen(player);
        if ((!ofChannel && (rooms.roomOf(player) != null))
                || ((party != null) && !party.isLeader(player))
                || !command.settings().isPossible()) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (ofChannel) {
            channelRooms.open(
                    player,
                    command.settings().toBuilder()
                            .maxMembers(ChannelRooms.MAX_MEMBERS)
                            .build());
        } else {
            rooms.open(player, command.settings());
        }
    }
}
