/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.view.ChannelLeadersListed;
import app.l2nx.highfive.matching.view.ChannelRoomMemberChanged;
import app.l2nx.highfive.matching.view.ChannelRoomMembersShown;
import app.l2nx.highfive.matching.view.ChannelRoomShown;
import app.l2nx.highfive.matching.view.ChannelRoomsListed;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;

/** What the windows of a matching room of a command channel show. */
public final class ChannelRoomWindows {
    private ChannelRoomWindows() {}

    /** The whole window for a member. */
    static void show(ChannelRoom room, Player viewer) {
        viewer.tell(room(room));
        viewer.tell(members(room, viewer));
    }

    static ChannelRoomShown room(ChannelRoom room) {
        return new ChannelRoomShown(RoomWindows.room(room.id(), room.settings(), room.region()));
    }

    static ChannelRoomMembersShown members(ChannelRoom room, Player viewer) {
        return new ChannelRoomMembersShown(
                room.standingOf(viewer),
                room.members().stream().map(member -> member(room, member)).toList());
    }

    static ChannelRoomMemberChanged change(Change change, ChannelRoom room, Player member) {
        return new ChannelRoomMemberChanged(change, member(room, member));
    }

    public static ChannelRoomsListed rooms(int page, Page<ChannelRoom> rooms) {
        return new ChannelRoomsListed(
                Math.max(page, 1),
                rooms.rows().stream()
                        .map(room -> new ChannelRoomsListed.Row(
                                RoomWindows.room(room.id(), room.settings(), room.region()),
                                room.channel().getLeader().getName(),
                                room.members().size()))
                        .toList());
    }

    public static ChannelLeadersListed leaders(ChannelRoom room) {
        return new ChannelLeadersListed(room.channel().getParties().stream()
                .map(Party::getLeader)
                .map(Player::getName)
                .toList());
    }

    private static ChannelRoomMembersShown.Member member(ChannelRoom room, Player member) {
        return new ChannelRoomMembersShown.Member(
                member.getObjectId(), RoomWindows.seeker(member), room.standingOf(member));
    }
}
