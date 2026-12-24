/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.matching.view.ChannelLeadersListed;
import app.l2nx.highfive.matching.view.ChannelRoomClosed;
import app.l2nx.highfive.matching.view.ChannelRoomMemberChanged;
import app.l2nx.highfive.matching.view.ChannelRoomMembersShown;
import app.l2nx.highfive.matching.view.ChannelRoomShown;
import app.l2nx.highfive.matching.view.ChannelRoomStanding;
import app.l2nx.highfive.matching.view.ChannelRoomsListed;
import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.matching.view.SeekingPlayer;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.wire.MpccRoomMember;
import app.l2nx.highfive.network.protocol.p267.wire.SExDismissMpccRoom;
import app.l2nx.highfive.network.protocol.p267.wire.SExListMpccWaiting;
import app.l2nx.highfive.network.protocol.p267.wire.SExManageMpccRoomMember;
import app.l2nx.highfive.network.protocol.p267.wire.SExMpccPartymasterList;
import app.l2nx.highfive.network.protocol.p267.wire.SExMpccRoomInfo;
import app.l2nx.highfive.network.protocol.p267.wire.SExMpccRoomMember;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ChannelRoomMappers implements P267Table {
    /** The numbers of the standings go on after those of a party room. */
    private static final int FIRST_STANDING = 3;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ChannelRoomsListed.class, event -> new SExListMpccWaiting(event.page(), rooms(event.rooms())))
                        .sizeHint(1_024),
                shared(ChannelRoomShown.class, event -> room(event.room())),
                shared(ChannelRoomClosed.class, _ -> new SExDismissMpccRoom()),
                shared(
                        ChannelRoomMemberChanged.class,
                        event -> new SExManageMpccRoomMember(event.change().ordinal(), member(event.member()))),
                shared(
                                ChannelRoomMembersShown.class,
                                event -> new SExMpccRoomMember(
                                        number(event.viewer()),
                                        event.members().stream()
                                                .map(ChannelRoomMappers::member)
                                                .toList()))
                        .sizeHint(1_024),
                shared(ChannelLeadersListed.class, event -> new SExMpccPartymasterList(event.names())));
    }

    private static SExMpccRoomInfo room(RoomShown room) {
        return SExMpccRoomInfo.builder()
                .id(room.id())
                .title(room.title())
                .lootType(room.lootType())
                .minLevel(room.minLevel())
                .maxLevel(room.maxLevel())
                .maxMembers(room.maxMembers())
                .region(room.region())
                .build();
    }

    private static List<SExListMpccWaiting.Room> rooms(List<ChannelRoomsListed.Row> rows) {
        return rows.stream()
                .map(row -> SExListMpccWaiting.Room.builder()
                        .id(row.room().id())
                        .title(row.room().title())
                        .region(row.room().region())
                        .minLevel(row.room().minLevel())
                        .maxLevel(row.room().maxLevel())
                        .memberCount(row.memberCount())
                        .maxMembers(row.room().maxMembers())
                        .leaderName(row.leaderName())
                        .build())
                .toList();
    }

    private static MpccRoomMember member(ChannelRoomMembersShown.Member member) {
        final SeekingPlayer player = member.player();
        return MpccRoomMember.builder()
                .objectId(member.handle())
                .name(player.name())
                .level(player.level())
                .classId(player.classId())
                .region(player.region())
                .standing(number(member.standing()))
                .build();
    }

    private static int number(ChannelRoomStanding standing) {
        return FIRST_STANDING + standing.ordinal();
    }
}
