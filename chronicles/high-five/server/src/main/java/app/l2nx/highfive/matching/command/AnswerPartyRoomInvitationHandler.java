/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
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
