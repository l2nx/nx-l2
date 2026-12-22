/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.ClanClosed;
import app.l2nx.highfive.clan.view.ClanDetails;
import app.l2nx.highfive.clan.view.ClanInvited;
import app.l2nx.highfive.clan.view.ClanJoined;
import app.l2nx.highfive.clan.view.ClanMemberChanged;
import app.l2nx.highfive.clan.view.ClanMemberJoined;
import app.l2nx.highfive.clan.view.ClanMemberLeft;
import app.l2nx.highfive.clan.view.ClanMemberView;
import app.l2nx.highfive.clan.view.ClanNamed;
import app.l2nx.highfive.clan.view.ClanShown;
import app.l2nx.highfive.clan.view.CrestShown;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.PledgeState;
import app.l2nx.protocol.game.p557.wire.SAllianceCrest;
import app.l2nx.protocol.game.p557.wire.SAskJoinPledge;
import app.l2nx.protocol.game.p557.wire.SJoinPledge;
import app.l2nx.protocol.game.p557.wire.SPledgeCrest;
import app.l2nx.protocol.game.p557.wire.SPledgeInfo;
import app.l2nx.protocol.game.p557.wire.SPledgeShowInfoUpdate;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListAdd;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListAll;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListDelete;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListDeleteAll;
import app.l2nx.protocol.game.p557.wire.SPledgeShowMemberListUpdate;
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
                shared(
                        ClanNamed.class,
                        event -> new SPledgeInfo(
                                ServerConfig.SERVER_ID, event.clanHandle(), event.name(), event.allianceName())),
                shared(CrestShown.class, ClanMappers::crest));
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

    private static SAskJoinPledge invited(ClanInvited event) {
        return new SAskJoinPledge(
                event.inviterHandle(), event.inviterName(), event.clanName(), event.subunit(), event.subunitName());
    }
}
