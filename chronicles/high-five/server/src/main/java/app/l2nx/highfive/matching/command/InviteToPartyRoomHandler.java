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
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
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
        if ((invited == null) || HiddenGameMasters.isHiddenFrom(invited, player)) {
            player.tell(MessageKey.PLAYER_NOT_ONLINE);
            return;
        }
        if (invited == player) {
            player.tell(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
            return;
        }
        if (PlayerRequests.ask(player, invited, new RoomInvitation(room.id()))) {
            invited.tell(new RoomInvited(player.getName(), room.settings().title()));
        }
    }
}
