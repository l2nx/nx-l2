/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.ClanClosed;
import app.l2nx.highfive.clan.view.ClanInvited;
import app.l2nx.highfive.clan.view.ClanJoined;
import app.l2nx.highfive.clan.view.ClanMemberChanged;
import app.l2nx.highfive.clan.view.ClanMemberJoined;
import app.l2nx.highfive.clan.view.ClanMemberLeft;
import app.l2nx.highfive.clan.view.ClanShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AskJoinPledge;
import app.l2nx.highfive.network.protocol.p267.serverpackets.JoinPledge;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeReceiveSubPledgeCreated;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowInfoUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListAll;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListDelete;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListDeleteAll;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ClanMappers implements P267Table {
    private static final int MAIN_UNIT = 0;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ClanShown.class, ClanMappers::window),
                shared(ClanJoined.class, event -> new JoinPledge(event.clanHandle())),
                shared(ClanChanged.class, event -> new PledgeShowInfoUpdate(event.clan())),
                shared(ClanMemberJoined.class, event -> new PledgeShowMemberListAdd(event.member())),
                shared(ClanMemberChanged.class, event -> new PledgeShowMemberListUpdate(event.member())),
                shared(ClanMemberLeft.class, event -> new PledgeShowMemberListDelete(event.memberName())),
                shared(ClanClosed.class, _ -> PledgeShowMemberListDeleteAll.STATIC_PACKET),
                shared(ClanInvited.class, AskJoinPledge::new));
    }

    private static List<ServerPacket> window(ClanShown event) {
        final List<ServerPacket> packets = new ArrayList<>();
        packets.add(new PledgeShowMemberListAll(
                event.clan(),
                event.members().stream()
                        .filter(member -> member.subunit() == MAIN_UNIT)
                        .toList()));
        event.subunits().stream().map(PledgeReceiveSubPledgeCreated::new).forEach(packets::add);
        event.members().stream()
                .filter(member -> member.subunit() != MAIN_UNIT)
                .map(PledgeShowMemberListAdd::new)
                .forEach(packets::add);
        return packets;
    }
}
