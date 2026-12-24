/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.chat.ChatBans;
import app.l2nx.highfive.chat.ChatRefusal;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.MatchingRoom;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.matching.RoomAnnouncements;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AnnouncePartyRoomHandler implements ContextCommandHandler<Player, AnnouncePartyRoom> {
    private final MatchingRooms rooms;
    private final RoomAnnouncements announcements;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, AnnouncePartyRoom command) {
        final MatchingRoom room = rooms.ownedBy(player);
        if (room == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final ChatRefusal ban = ChatBans.toEverybody(player);
        if (ban != null) {
            ban.tell(player);
            return;
        }
        if (room.isFull()) {
            player.tell(MessageKey.THE_PARTY_ROOM_IS_FULL_NO_MORE_CHARACTERS_CAN_BE_INVITED_IN);
            return;
        }
        if (!announcements.announce(room)) {
            player.tell(ServerText.ROOM_ANNOUNCED_TOO_OFTEN);
        }
    }
}
