/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.clan.view.AllianceInvited;
import app.l2nx.highfive.clan.view.AllianceShown;
import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.ClanClosed;
import app.l2nx.highfive.clan.view.ClanInspected;
import app.l2nx.highfive.clan.view.ClanInvited;
import app.l2nx.highfive.clan.view.ClanJoined;
import app.l2nx.highfive.clan.view.ClanMemberChanged;
import app.l2nx.highfive.clan.view.ClanMemberJoined;
import app.l2nx.highfive.clan.view.ClanMemberLeft;
import app.l2nx.highfive.clan.view.ClanMemberShown;
import app.l2nx.highfive.clan.view.ClanNamed;
import app.l2nx.highfive.clan.view.ClanShown;
import app.l2nx.highfive.clan.view.ClanStatusShown;
import app.l2nx.highfive.clan.view.CrestShown;
import app.l2nx.highfive.clan.view.MemberRankShown;
import app.l2nx.highfive.clan.view.RankPrivilegesShown;
import app.l2nx.highfive.clan.view.RanksShown;
import app.l2nx.highfive.clan.view.WarsShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AllianceInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AllyCrest;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AskJoinAlly;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AskJoinPledge;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPledgeEmblem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewPledgeInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.JoinPledge;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ManagePledgePower;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeCrest;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgePowerGradeList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeReceiveMemberInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeReceivePowerInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeReceiveSubPledgeCreated;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeReceiveWarList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowInfoUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListAll;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListDelete;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListDeleteAll;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeStatusChanged;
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
                shared(ClanInvited.class, AskJoinPledge::new),
                shared(ClanStatusShown.class, PledgeStatusChanged::new),
                shared(ClanInspected.class, GMViewPledgeInfo::new),
                shared(AllianceInvited.class, AskJoinAlly::new),
                shared(AllianceShown.class, AllianceInfo::new),
                shared(ClanNamed.class, PledgeInfo::new),
                shared(CrestShown.class, ClanMappers::crest),
                shared(RanksShown.class, PledgePowerGradeList::new),
                shared(RankPrivilegesShown.class, ManagePledgePower::new),
                shared(MemberRankShown.class, PledgeReceivePowerInfo::new),
                shared(ClanMemberShown.class, PledgeReceiveMemberInfo::new),
                shared(WarsShown.class, PledgeReceiveWarList::new));
    }

    private static ServerPacket crest(CrestShown event) {
        return switch (event.type()) {
            case PLEDGE -> new PledgeCrest(event.crestId(), event.picture());
            case ALLY -> new AllyCrest(event.crestId(), event.picture());
            case PLEDGE_LARGE -> new ExPledgeEmblem(event.crestId(), event.picture());
        };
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
