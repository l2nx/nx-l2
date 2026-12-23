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
import app.l2nx.highfive.matching.RoomInvitation;
import app.l2nx.highfive.matching.view.RoomInvited;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class InviteToPartyRoomHandler implements ContextCommandHandler<Player, InviteToPartyRoom> {
    private final MatchingRooms rooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, InviteToPartyRoom command) {
        final MatchingRoom room = rooms.ownedBy(player);
        if (room == null) {
            player.tell(MessageKey.ONLY_A_ROOM_LEADER_MAY_INVITE_OTHERS_TO_A_PARTY_ROOM);
            return;
        }
        if (room.isFull()) {
            player.tell(MessageKey.THE_PARTY_ROOM_IS_FULL_NO_MORE_CHARACTERS_CAN_BE_INVITED_IN);
            return;
        }
        final Player invited = World.getPlayer(command.name());
        if (invited == null) {
            player.tell(MessageKey.PLAYER_NOT_ONLINE);
            return;
        }
        if (PlayerRequests.ask(player, invited, new RoomInvitation(room.id()))) {
            invited.tell(new RoomInvited(player.getName(), room.settings().title()));
        }
    }
}
