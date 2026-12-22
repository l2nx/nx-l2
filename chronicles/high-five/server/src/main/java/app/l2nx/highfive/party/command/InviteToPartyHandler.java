/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.party.PartyInvitation;
import app.l2nx.highfive.party.PartyRules;
import app.l2nx.highfive.party.view.PartyInvited;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class InviteToPartyHandler implements ContextCommandHandler<Player, InviteToParty> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player inviter, InviteToParty command) {
        final Player invited = World.getPlayer(command.name());
        if (invited == null) {
            inviter.tell(MessageKey.YOU_MUST_FIRST_SELECT_A_USER_TO_INVITE_TO_YOUR_PARTY);
            return;
        }
        final ViewEvent refusal = PartyRules.refusal(inviter, invited);
        if (refusal != null) {
            inviter.tell(refusal);
            return;
        }
        final Party party = inviter.getParty();
        final PartyDistributionType distribution = party == null ? command.distribution() : party.getDistributionType();
        if ((distribution == null) || !PlayerRequests.ask(inviter, invited, new PartyInvitation(party, distribution))) {
            return;
        }
        inviter.tell(MessageShown.builder(MessageKey.C1_HAS_BEEN_INVITED_TO_THE_PARTY)
                .text(invited.getName())
                .build());
        invited.tell(new PartyInvited(inviter.getName(), distribution));
    }
}
