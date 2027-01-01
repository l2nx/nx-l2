/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.view.RoomMemberChanged;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;
import app.l2nx.highfive.matching.view.RoomMembersShown;
import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.matching.view.RoomStanding;
import app.l2nx.highfive.matching.view.RoomsListed;
import app.l2nx.highfive.matching.view.SeekersListed;
import app.l2nx.highfive.matching.view.SeekingPlayer;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.reflection.Reentries;

/** What the windows of party matching show. */
public final class RoomWindows {
    private RoomWindows() {}

    /** The whole window for a member. */
    public static void show(MatchingRoom room, Player viewer) {
        viewer.tell(room(room));
        viewer.tell(members(room, viewer));
    }

    static RoomMembersShown members(MatchingRoom room, Player viewer) {
        return new RoomMembersShown(
                standing(room, viewer),
                room.members().stream().map(member -> member(room, member)).toList());
    }

    static RoomShown room(MatchingRoom room) {
        return room(room.id(), room.settings(), room.region());
    }

    static RoomShown room(int id, RoomSettings settings, int region) {
        return RoomShown.builder()
                .id(id)
                .title(settings.title())
                .lootType(settings.lootType())
                .minLevel(settings.minLevel())
                .maxLevel(settings.maxLevel())
                .maxMembers(settings.maxMembers())
                .region(region)
                .build();
    }

    static RoomMemberChanged change(Change change, MatchingRoom room, Player member) {
        return new RoomMemberChanged(change, member(room, member));
    }

    public static RoomsListed rooms(int page, Page<MatchingRoom> rooms) {
        return new RoomsListed(
                Math.max(page, 1), rooms.rows().stream().map(RoomWindows::row).toList());
    }

    public static SeekersListed seekers(Page<Player> page) {
        return new SeekersListed(
                page.total(), page.rows().stream().map(RoomWindows::seeker).toList());
    }

    private static RoomsListed.Row row(MatchingRoom room) {
        return new RoomsListed.Row(
                room(room),
                room.owner().getName(),
                room.members().stream()
                        .map(member ->
                                new RoomsListed.Member(member.getPlayerClass().getId(), member.getName()))
                        .toList());
    }

    private static RoomMembersShown.Member member(MatchingRoom room, Player member) {
        return new RoomMembersShown.Member(member.getObjectId(), seeker(member), standing(room, member));
    }

    static SeekingPlayer seeker(Player player) {
        return SeekingPlayer.builder()
                .name(player.getName())
                .classId(PlayerClasses.of(player).getActive())
                .level(player.getLevel())
                .region(MapRegionData.getInstance().getBBs(player))
                .lockedReflections(Reentries.lockedNow(player))
                .build();
    }

    private static RoomStanding standing(MatchingRoom room, Player member) {
        if (room.owner() == member) {
            return RoomStanding.OWNER;
        }
        final Party party = room.owner().getParty();
        return (party != null) && (party == member.getParty()) ? RoomStanding.IN_PARTY_OF_OWNER : RoomStanding.GUEST;
    }
}
