/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoom;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.entity.groups.matching.PartyMatchWaitingList;
import app.l2nx.highfive.party.model.RoomMembership;
import org.springframework.stereotype.Component;

/** Which party matching room a player is in. The room keeps the list of its members itself. */
@Component
public class PartyMatchingRooms implements PlayerLifecycle {
    public static void enter(Player player, int room) {
        RoomMembership.KEY.attach(player, new RoomMembership(room));
    }

    public static void leave(Player player) {
        RoomMembership.KEY.detach(player);
    }

    /** @return why the player may not enter the room; {@code null} when they may */
    public static RoomRefusal refusal(Player player, PartyMatchRoom room) {
        if (liveRoomOf(player) != null) {
            return RoomRefusal.IN_A_ROOM;
        }

        if ((player.getLevel() < room.getMinLevel()) || (player.getLevel() > room.getMaxLevel())) {
            return RoomRefusal.LEVEL;
        }

        return room.isFull() ? RoomRefusal.FULL : null;
    }

    /** @return the room the player is in; {@code null} also when only the number of a room that is gone is left */
    public static PartyMatchRoom liveRoomOf(Player player) {
        final PartyMatchRoom room = PartyMatchRoomList.getInstance().getRoom(roomOf(player));
        return (room != null) && room.containsMember(player) ? room : null;
    }

    public static boolean isInRoom(Player player) {
        return RoomMembership.KEY.get(player) != null;
    }

    /** @return 0 when the player is in no room; no room has this id */
    public static int roomOf(Player player) {
        final RoomMembership membership = RoomMembership.KEY.get(player);
        return membership == null ? 0 : membership.room();
    }

    @Override
    public void leaving(Player player) {
        PartyMatchWaitingList.getInstance().removePlayer(player);
        final PartyMatchRoom room = PartyMatchRoomList.getInstance().getRoom(roomOf(player));
        if (room != null) {
            room.deleteMember(player);
        }
    }
}
