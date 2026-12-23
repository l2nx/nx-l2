/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AskJoinParty;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAskJoinMPCC;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAskModifyPartyLooting;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExCloseMPCC;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExMPCCPartyInfoUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExMPCCShowPartyMemberInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExMultiPartyCommandChannelInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExOpenMPCC;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyPetWindow;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyPetWindowDelete;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExSetPartyLooting;
import app.l2nx.highfive.network.protocol.p267.serverpackets.JoinParty;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartyMemberPosition;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowAll;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowDelete;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowDeleteAll;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySpelled;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.view.ChannelClosed;
import app.l2nx.highfive.party.view.ChannelInvited;
import app.l2nx.highfive.party.view.ChannelOpened;
import app.l2nx.highfive.party.view.ChannelPartyChanged;
import app.l2nx.highfive.party.view.ChannelPartyShown;
import app.l2nx.highfive.party.view.ChannelShown;
import app.l2nx.highfive.party.view.PartyClosed;
import app.l2nx.highfive.party.view.PartyDistributionAsked;
import app.l2nx.highfive.party.view.PartyDistributionDecided;
import app.l2nx.highfive.party.view.PartyInvitationAnswered;
import app.l2nx.highfive.party.view.PartyInvited;
import app.l2nx.highfive.party.view.PartyMemberChanged;
import app.l2nx.highfive.party.view.PartyMemberJoined;
import app.l2nx.highfive.party.view.PartyMemberLeft;
import app.l2nx.highfive.party.view.PartyPositionsShown;
import app.l2nx.highfive.party.view.PartyShown;
import app.l2nx.highfive.party.view.PartySummonChanged;
import app.l2nx.highfive.party.view.PartySummonLeft;
import app.l2nx.highfive.party.view.PartySummonShown;
import app.l2nx.highfive.skill.view.PartyMemberAbnormalsShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class PartyMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(PartyInvited.class, event -> new AskJoinParty(event.inviterName(), event.distribution())),
                shared(PartyInvitationAnswered.class, event -> new JoinParty(numberOf(event.answer()))),
                shared(PartyMemberChanged.class, PartySmallWindowUpdate::new),
                shared(PartyShown.class, PartySmallWindowAll::new),
                shared(PartyClosed.class, _ -> PartySmallWindowDeleteAll.STATIC_PACKET),
                shared(PartyMemberJoined.class, PartySmallWindowAdd::new),
                shared(PartyMemberLeft.class, PartySmallWindowDelete::new),
                shared(PartyMemberAbnormalsShown.class, PartySpelled::new),
                shared(PartySummonShown.class, event -> new ExPartyPetWindow(true, event.summon())),
                shared(PartySummonChanged.class, event -> new ExPartyPetWindow(false, event.summon())),
                shared(PartySummonLeft.class, event -> new ExPartyPetWindowDelete(event.summon())),
                shared(PartyPositionsShown.class, PartyMemberPosition::new),
                shared(PartyDistributionAsked.class, ExAskModifyPartyLooting::new),
                shared(PartyDistributionDecided.class, ExSetPartyLooting::new),
                shared(ChannelOpened.class, _ -> ExOpenMPCC.STATIC_PACKET),
                shared(ChannelClosed.class, _ -> new ExCloseMPCC()),
                shared(ChannelInvited.class, event -> new ExAskJoinMPCC(event.inviterName())),
                shared(ChannelPartyChanged.class, ExMPCCPartyInfoUpdate::new),
                shared(ChannelShown.class, ExMultiPartyCommandChannelInfo::new),
                shared(ChannelPartyShown.class, ExMPCCShowPartyMemberInfo::new));
    }

    private static int numberOf(PartyAnswer answer) {
        return switch (answer) {
            case ACCEPTED -> 1;
            case DECLINED -> 0;
            case REFUSES_ALL -> -1;
        };
    }
}
