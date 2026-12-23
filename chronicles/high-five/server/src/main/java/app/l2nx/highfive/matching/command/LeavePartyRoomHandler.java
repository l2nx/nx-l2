/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.MatchingRoom;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class LeavePartyRoomHandler implements ContextCommandHandler<Player, LeavePartyRoom> {
    private final MatchingRooms rooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, LeavePartyRoom command) {
        final MatchingRoom room = rooms.roomOf(player);
        // Who is in the party of the owner only closes the window.
        if ((room == null) || (room.id() != command.room()) || isInPartyOfOwner(player, room)) {
            return;
        }
        rooms.leave(player);
        player.tell(MessageKey.YOU_HAVE_EXITED_THE_PARTY_ROOM);
    }

    private static boolean isInPartyOfOwner(Player player, MatchingRoom room) {
        return player.isInParty() && (player.getParty() == room.owner().getParty());
    }
}
