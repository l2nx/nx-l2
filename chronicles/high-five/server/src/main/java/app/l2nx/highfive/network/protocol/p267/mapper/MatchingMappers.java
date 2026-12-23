/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.matching.view.RoomClosed;
import app.l2nx.highfive.matching.view.RoomInvited;
import app.l2nx.highfive.matching.view.RoomMemberChanged;
import app.l2nx.highfive.matching.view.RoomMembersShown;
import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.matching.view.RoomsListed;
import app.l2nx.highfive.matching.view.SeekersListed;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAskJoinPartyRoom;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExClosePartyRoom;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExListPartyMatchingWaitingRoom;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExManagePartyRoomMember;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyRoomMember;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ListPartyWating;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartyMatchDetail;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class MatchingMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(RoomShown.class, PartyMatchDetail::new),
                shared(RoomMembersShown.class, ExPartyRoomMember::new),
                shared(RoomMemberChanged.class, ExManagePartyRoomMember::new),
                shared(RoomClosed.class, _ -> new ExClosePartyRoom()),
                shared(RoomsListed.class, ListPartyWating::new),
                shared(RoomInvited.class, event -> new ExAskJoinPartyRoom(event.inviterName())),
                shared(SeekersListed.class, ExListPartyMatchingWaitingRoom::new));
    }
}
