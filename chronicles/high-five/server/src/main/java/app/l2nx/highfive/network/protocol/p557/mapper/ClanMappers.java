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
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.clan.view.AllianceInvited;
import app.l2nx.highfive.clan.view.AllianceShown;
import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.ClanClosed;
import app.l2nx.highfive.clan.view.ClanDetails;
import app.l2nx.highfive.clan.view.ClanInspected;
import app.l2nx.highfive.clan.view.ClanInvited;
import app.l2nx.highfive.clan.view.ClanJoined;
import app.l2nx.highfive.clan.view.ClanMemberChanged;
import app.l2nx.highfive.clan.view.ClanMemberJoined;
import app.l2nx.highfive.clan.view.ClanMemberLeft;
import app.l2nx.highfive.clan.view.ClanMemberShown;
import app.l2nx.highfive.clan.view.ClanMemberView;
import app.l2nx.highfive.clan.view.ClanNamed;
import app.l2nx.highfive.clan.view.ClanShown;
import app.l2nx.highfive.clan.view.ClanStatusShown;
import app.l2nx.highfive.clan.view.CrestShown;
import app.l2nx.highfive.clan.view.MemberRankShown;
import app.l2nx.highfive.clan.view.RankPrivilegesShown;
import app.l2nx.highfive.clan.view.RanksShown;
import app.l2nx.highfive.clan.view.WarsShown;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.CManagePledgePower;
import app.l2nx.protocol.game.p557.wire.PledgeState;
import app.l2nx.protocol.game.p557.wire.SAllianceCrest;
import app.l2nx.protocol.game.p557.wire.SAllianceInfo;
import app.l2nx.protocol.game.p557.wire.SAskJoinAlliance;
import app.l2nx.protocol.game.p557.wire.SAskJoinPledge;
import app.l2nx.protocol.game.p557.wire.SExPledgePowerGradeList;
import app.l2nx.protocol.game.p557.wire.SExSubpledgeUpdated;
import app.l2nx.protocol.game.p557.wire.SExViewPledgeMemberInfo;
import app.l2nx.protocol.game.p557.wire.SExViewPledgePower;
import app.l2nx.protocol.game.p557.wire.SExViewPledgeWarlist;
import app.l2nx.protocol.game.p557.wire.SGmViewPledgeInfo;
import app.l2nx.protocol.game.p557.wire.SJoinPledge;
import app.l2nx.protocol.game.p557.wire.SManagePledgePower;
import app.l2nx.protocol.game.p557.wire.SPledgeCrest;
import app.l2nx.protocol.game.p557.wire.SPledgeInfo;
import app.l2nx.protocol.game.p557.wire.SPledgeShowInfoUpdate;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListAdd;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListAll;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListDelete;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListDeleteAll;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListUpdate;
import app.l2nx.protocol.game.p557.wire.SPledgeStatusChanged;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ClanMappers implements P557Table {
    private static final int MAIN_UNIT = 0;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ClanShown.class, ClanMappers::window),
                shared(ClanJoined.class, event -> new SJoinPledge(event.clanHandle())),
                shared(ClanChanged.class, event -> changed(event.clan())),
                shared(ClanMemberJoined.class, event -> joined(event.member())),
                shared(ClanMemberChanged.class, event -> changed(event.member())),
                shared(ClanMemberLeft.class, event -> new SPledgeShowMemberListDelete(event.memberName())),
                shared(ClanClosed.class, _ -> new SPledgeShowMemberListDeleteAll()),
                shared(ClanInvited.class, ClanMappers::invited),
                shared(ClanStatusShown.class, ClanMappers::status),
                shared(ClanInspected.class, ClanMappers::inspected),
                shared(
                        AllianceInvited.class,
                        event ->
                                new SAskJoinAlliance(event.inviterHandle(), event.allianceName(), event.inviterName())),
                shared(AllianceShown.class, ClanMappers::alliance),
                shared(
                        ClanNamed.class,
                        event -> new SPledgeInfo(
                                ServerConfig.SERVER_ID, event.clanHandle(), event.name(), event.allianceName())),
                shared(CrestShown.class, ClanMappers::crest),
                shared(RanksShown.class, event -> new SExPledgePowerGradeList(event.first(), event.last())),
                shared(
                        RankPrivilegesShown.class,
                        event -> new SManagePledgePower(
                                event.clanHandle(), CManagePledgePower.SHOW, event.privileges())),
                shared(
                        MemberRankShown.class,
                        event -> new SExViewPledgePower(event.rank(), event.memberName(), event.privileges())),
                shared(ClanMemberShown.class, ClanMappers::member),
                shared(WarsShown.class, ClanMappers::wars));
    }

    private static WirePacket crest(CrestShown event) {
        return switch (event.type()) {
            case PLEDGE -> new SPledgeCrest(event.clanHandle(), event.crestId(), event.picture());
            case ALLY -> new SAllianceCrest(event.crestId(), event.clanHandle(), event.picture());
            // Another picture in this client (#535).
            case PLEDGE_LARGE -> null;
        };
    }

    private static List<Object> window(ClanShown event) {
        final ClanDetails clan = event.clan();
        final List<Object> packets = new ArrayList<>();
        packets.add(SPledgeShowMemberListAll.builder()
                .clanId(clan.handle())
                .serverId(ServerConfig.SERVER_ID)
                .name(clan.name())
                .leaderName(clan.leaderName())
                .state(state(clan))
                .members(event.members().stream()
                        .filter(member -> member.subunit() == MAIN_UNIT)
                        .map(ClanMappers::row)
                        .toList())
                .build());
        event.subunits().stream()
                .map(subunit -> new SExSubpledgeUpdated(subunit.id(), subunit.name(), subunit.leaderName()))
                .forEach(packets::add);
        event.members().stream()
                .filter(member -> member.subunit() != MAIN_UNIT)
                .map(ClanMappers::joined)
                .forEach(packets::add);
        return packets;
    }

    private static SPledgeShowMemberListAll.Member row(ClanMemberView member) {
        return SPledgeShowMemberListAll.Member.builder()
                .name(member.name())
                .level(member.level())
                .classId(member.classId())
                .female(member.female())
                .race(member.raceOrdinal())
                .onlineId(onlineId(member))
                .sponsored(member.sponsored())
                .build();
    }

    private static SPledgeShowInfoUpdate changed(ClanDetails clan) {
        return new SPledgeShowInfoUpdate(clan.handle(), ServerConfig.SERVER_ID, state(clan));
    }

    private static PledgeState state(ClanDetails clan) {
        return PledgeState.builder()
                .crestId(clan.crestId())
                .level(clan.level())
                .castleId(clan.castleId())
                .hideoutId(clan.clanHallId())
                .fortId(clan.fortId())
                .rank(clan.rank())
                .reputation(clan.reputation())
                .allyId(clan.allianceId())
                .allyName(clan.allianceName())
                .allyCrestId(clan.allianceCrestId())
                .atWar(clan.atWar())
                .build();
    }

    private static SPledgeShowMemberListAdd joined(ClanMemberView member) {
        return SPledgeShowMemberListAdd.builder()
                .name(member.name())
                .level(member.level())
                .classId(member.classId())
                .female(member.female())
                .race(member.raceOrdinal())
                .onlineId(onlineId(member))
                .pledgeType(member.subunit())
                .build();
    }

    private static SPledgeShowMemberListUpdate changed(ClanMemberView member) {
        return SPledgeShowMemberListUpdate.builder()
                .name(member.name())
                .level(member.level())
                .classId(member.classId())
                .female(member.female())
                .race(member.raceOrdinal())
                .objectId(onlineId(member))
                .pledgeType(member.subunit())
                .sponsored(member.sponsored())
                .online(member.online())
                .build();
    }

    private static int onlineId(ClanMemberView member) {
        return member.online() ? member.handle() : 0;
    }

    private static SExViewPledgeMemberInfo member(ClanMemberShown event) {
        return SExViewPledgeMemberInfo.builder()
                .pledgeType(event.subunit())
                .name(event.name())
                .title(event.title())
                .rank(event.rank())
                .unitName(event.unitName())
                .linkedName(event.linkedName())
                .titleColor(event.titleColor())
                .build();
    }

    private static SExViewPledgeWarlist wars(WarsShown event) {
        final int oneSided = event.against() ? SExViewPledgeWarlist.DECLARED_AGAINST : SExViewPledgeWarlist.DECLARED;
        return new SExViewPledgeWarlist(
                event.against() ? 1 : 0,
                event.wars().stream()
                        .map(war -> new SExViewPledgeWarlist.War(
                                war.clanName(), war.mutual() ? SExViewPledgeWarlist.MUTUAL : oneSided))
                        .toList());
    }

    private static SAllianceInfo alliance(AllianceShown event) {
        return SAllianceInfo.builder()
                .name(event.name())
                .total(event.members())
                .online(event.online())
                .leaderClanName(event.leadingClanName())
                .leaderName(event.leaderName())
                .pledges(event.clans().stream()
                        .map(clan -> SAllianceInfo.Pledge.builder()
                                .name(clan.name())
                                .level(clan.level())
                                .leaderName(clan.leaderName())
                                .total(clan.members())
                                .online(clan.online())
                                .build())
                        .toList())
                .build();
    }

    private static SPledgeStatusChanged status(ClanStatusShown event) {
        final ClanDetails clan = event.clan();
        return new SPledgeStatusChanged(
                ServerConfig.SERVER_ID,
                event.leaderHandle(),
                clan.handle(),
                clan.crestId(),
                clan.allianceId(),
                clan.allianceCrestId());
    }

    private static SGmViewPledgeInfo inspected(ClanInspected event) {
        final ClanDetails clan = event.window().clan();
        return SGmViewPledgeInfo.builder()
                .playerName(event.playerName())
                .clanId(clan.handle())
                .name(clan.name())
                .leaderName(clan.leaderName())
                .state(state(clan))
                .members(event.window().members().stream().map(ClanMappers::row).toList())
                .build();
    }

    private static SAskJoinPledge invited(ClanInvited event) {
        return new SAskJoinPledge(
                event.inviterHandle(), event.inviterName(), event.clanName(), event.subunit(), event.subunitName());
    }
}
