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
import app.l2nx.highfive.matching.MatchingRoom;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.matching.PartySeekers;
import app.l2nx.highfive.matching.RoomWindows;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ListPartyRoomsHandler implements ContextCommandHandler<Player, ListPartyRooms> {
    private final MatchingRooms rooms;
    private final PartySeekers seekers;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ListPartyRooms command) {
        final MatchingRoom room = rooms.roomOf(player);
        if (room != null) {
            RoomWindows.show(room, player);
            return;
        }
        final Party party = player.getParty();
        if ((party != null) && !party.isLeader(player)) {
            player.tell(MessageKey.THE_LIST_OF_PARTY_ROOMS_CAN_ONLY_BE_VIEWED_BY_A_PERSON_WHO_IS_NOT_PART_OF_A_PARTY);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            return;
        }
        if (party == null) {
            seekers.add(player);
        }
        player.tell(RoomWindows.rooms(
                command.page(), rooms.page(command.page(), command.search().by(player))));
    }
}
