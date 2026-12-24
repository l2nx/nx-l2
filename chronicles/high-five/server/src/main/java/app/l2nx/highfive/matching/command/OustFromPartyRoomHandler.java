/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.MatchingRoom;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.matching.PartySeekers;
import app.l2nx.highfive.matching.RoomSearch;
import app.l2nx.highfive.matching.RoomWindows;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OustFromPartyRoomHandler implements ContextCommandHandler<Player, OustFromPartyRoom> {
    private final MatchingRooms rooms;
    private final PartySeekers seekers;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, OustFromPartyRoom command) {
        final MatchingRoom room = rooms.ownedBy(player);
        final Player member = World.getPlayer(command.memberHandle());
        if ((room == null) || (member == null) || (member == player) || (rooms.roomOf(member) != room)) {
            return;
        }
        if (member.isInParty() && (member.getParty() == player.getParty())) {
            player.tell(MessageKey.YOU_CANNOT_DISMISS_A_PARTY_MEMBER_BY_FORCE);
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        rooms.leave(member);
        if (!member.isInParty()) {
            seekers.add(member);
        }
        member.tell(RoomWindows.rooms(1, rooms.page(1, RoomSearch.ALL.by(member))));
        member.tell(MessageKey.YOU_HAVE_BEEN_OUSTED_FROM_THE_PARTY_ROOM);
    }
}
