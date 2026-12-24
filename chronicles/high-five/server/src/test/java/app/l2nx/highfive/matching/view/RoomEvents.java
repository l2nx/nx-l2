/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import java.util.List;

public final class RoomEvents {
    public static final RoomShown SHOWN = RoomShown.builder()
            .id(7)
            .title("A")
            .lootType(1)
            .minLevel(2)
            .maxLevel(3)
            .maxMembers(9)
            .region(5)
            .build();
    private static final SeekingPlayer PLAYER = SeekingPlayer.builder()
            .name("B")
            .classId(88)
            .level(85)
            .region(5)
            .lockedReflections(List.of(80))
            .build();
    private static final RoomMembersShown.Member MEMBER =
            new RoomMembersShown.Member(0x11, PLAYER, RoomStanding.IN_PARTY_OF_OWNER);
    public static final ChannelRoomMembersShown.Member GUEST_OF_CHANNEL =
            new ChannelRoomMembersShown.Member(0x11, PLAYER, ChannelRoomStanding.GUEST);
    public static final RoomMembersShown MEMBERS = new RoomMembersShown(RoomStanding.OWNER, List.of(MEMBER));
    public static final RoomMemberChanged LEFT = new RoomMemberChanged(RoomMemberChanged.Change.LEFT, MEMBER);
    public static final RoomsListed LISTED =
            new RoomsListed(17, List.of(new RoomsListed.Row(SHOWN, "B", List.of(new RoomsListed.Member(88, "B")))));
    public static final SeekersListed SEEKERS = new SeekersListed(65, List.of(PLAYER));

    private RoomEvents() {}
}
