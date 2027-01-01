/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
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
        if ((invited == null) || HiddenGameMasters.isHiddenFrom(invited, inviter)) {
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
