/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.view.PartyInvitationAnswered;
import app.l2nx.highfive.party.view.PartyInvited;
import app.l2nx.protocol.game.p557.wire.SAskJoinParty;
import app.l2nx.protocol.game.p557.wire.SJoinParty;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class PartyMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        PartyInvited.class,
                        event -> new SAskJoinParty(
                                event.inviterName(), event.distribution().getId())),
                shared(
                        PartyInvitationAnswered.class,
                        event -> new SJoinParty(
                                numberOf(event.answer()),
                                event.distribution() == null
                                        ? 0
                                        : event.distribution().getId())));
    }

    private static int numberOf(PartyAnswer answer) {
        return switch (answer) {
            case ACCEPTED -> 1;
            case DECLINED -> 0;
            case REFUSES_ALL -> -1;
        };
    }
}
