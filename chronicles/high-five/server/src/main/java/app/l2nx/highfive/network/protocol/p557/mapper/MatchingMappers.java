/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.matching.view.PartyRoomAnnounced;
import app.l2nx.highfive.matching.view.RoomClosed;
import app.l2nx.highfive.matching.view.RoomInvited;
import app.l2nx.highfive.matching.view.RoomMemberChanged;
import app.l2nx.highfive.matching.view.RoomMembersShown;
import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.matching.view.RoomsListed;
import app.l2nx.highfive.matching.view.SeekersListed;
import app.l2nx.highfive.matching.view.SeekingPlayer;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.RoomMember;
import app.l2nx.protocol.game.p557.wire.SExAskJoinPartyRoom;
import app.l2nx.protocol.game.p557.wire.SExClosePartyRoom;
import app.l2nx.protocol.game.p557.wire.SExListPartyMatchingWaitingRoom;
import app.l2nx.protocol.game.p557.wire.SExManagePartyRoomMember;
import app.l2nx.protocol.game.p557.wire.SExPartyRoomAnnounce;
import app.l2nx.protocol.game.p557.wire.SExPartyRoomMember;
import app.l2nx.protocol.game.p557.wire.SListPartyWaiting;
import app.l2nx.protocol.game.p557.wire.SPartyRoomInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class MatchingMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(RoomShown.class, MatchingMappers::room),
                shared(
                                RoomMembersShown.class,
                                event -> new SExPartyRoomMember(
                                        event.viewer().ordinal(),
                                        event.members().stream()
                                                .map(MatchingMappers::member)
                                                .toList()))
                        .sizeHint(1_024),
                shared(
                        RoomMemberChanged.class,
                        event -> new SExManagePartyRoomMember(event.change().ordinal(), member(event.member()))),
                shared(RoomClosed.class, _ -> new SExClosePartyRoom()),
                shared(PartyRoomAnnounced.class, MatchingMappers::announcement),
                shared(
                                RoomsListed.class,
                                event -> new SListPartyWaiting(
                                        event.total(),
                                        event.rooms().stream()
                                                .map(MatchingMappers::row)
                                                .toList()))
                        .sizeHint(4_096),
                shared(RoomInvited.class, event -> new SExAskJoinPartyRoom(event.inviterName(), event.title())),
                shared(
                                SeekersListed.class,
                                event -> new SExListPartyMatchingWaitingRoom(
                                        event.total(),
                                        event.players().stream()
                                                .map(MatchingMappers::seeker)
                                                .toList()))
                        .sizeHint(4_096));
    }

    private static SExPartyRoomAnnounce announcement(PartyRoomAnnounced event) {
        final RoomShown room = event.room();
        return SExPartyRoomAnnounce.builder()
                .ownerName(event.ownerName())
                .title(room.title())
                .serverId(ServerConfig.SERVER_ID)
                .roomId(room.id())
                .minLevel(room.minLevel())
                .maxLevel(room.maxLevel())
                .memberCount(event.memberCount())
                .build();
    }

    private static SPartyRoomInfo room(RoomShown room) {
        return SPartyRoomInfo.builder()
                .id(room.id())
                .title(room.title())
                .lootType(room.lootType())
                .minLevel(room.minLevel())
                .maxLevel(room.maxLevel())
                .maxMembers(room.maxMembers())
                .region(room.region())
                .build();
    }

    private static RoomMember member(RoomMembersShown.Member member) {
        final SeekingPlayer player = member.player();
        return RoomMember.builder()
                .objectId(member.handle())
                .name(player.name())
                .classId(player.classId())
                .level(player.level())
                .region(player.region())
                .standing(member.standing().ordinal())
                .locked(player.lockedReflections())
                .build();
    }

    private static SListPartyWaiting.Room row(RoomsListed.Row row) {
        final RoomShown room = row.room();
        return SListPartyWaiting.Room.builder()
                .id(room.id())
                .title(room.title())
                .region(room.region())
                .minLevel(room.minLevel())
                .maxLevel(room.maxLevel())
                .maxMembers(room.maxMembers())
                .ownerName(row.ownerName())
                .members(row.members().stream()
                        .map(member -> new SListPartyWaiting.Member(member.classId(), member.name()))
                        .toList())
                .build();
    }

    private static SExListPartyMatchingWaitingRoom.Seeker seeker(SeekingPlayer player) {
        return new SExListPartyMatchingWaitingRoom.Seeker(
                player.name(), player.classId(), player.level(), player.region(), player.lockedReflections());
    }
}
