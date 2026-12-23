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
import app.l2nx.highfive.matching.RoomInvitation;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AnswerPartyRoomInvitationHandler implements ContextCommandHandler<Player, AnswerPartyRoomInvitation> {
    private final MatchingRooms rooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, AnswerPartyRoomInvitation command) {
        final ReceivedRequest<RoomInvitation> received =
                PlayerRequests.take(player, RoomInvitation.class, command.accepted());
        if (received == null) {
            player.tell(MessageKey.PLAYER_NOT_ONLINE);
            return;
        }
        if (!command.accepted()) {
            received.from()
                    .tell(MessageKey.THE_RECIPIENT_OF_YOUR_INVITATION_DID_NOT_ACCEPT_THE_PARTY_MATCHING_INVITATION);
            return;
        }
        final MatchingRoom room = rooms.ownedBy(received.from());
        if ((room == null) || (room.id() != received.request().room())) {
            player.tell(ServerText.INVITATION_NO_LONGER_VALID);
            return;
        }
        rooms.enter(player, room);
    }
}
