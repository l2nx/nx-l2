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
