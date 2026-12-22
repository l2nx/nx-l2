/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AskJoinParty;
import app.l2nx.highfive.network.protocol.p267.serverpackets.JoinParty;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.view.PartyInvitationAnswered;
import app.l2nx.highfive.party.view.PartyInvited;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class PartyMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(PartyInvited.class, event -> new AskJoinParty(event.inviterName(), event.distribution())),
                shared(PartyInvitationAnswered.class, event -> new JoinParty(numberOf(event.answer()))));
    }

    private static int numberOf(PartyAnswer answer) {
        return switch (answer) {
            case ACCEPTED -> 1;
            case DECLINED -> 0;
            case REFUSES_ALL -> -1;
        };
    }
}
