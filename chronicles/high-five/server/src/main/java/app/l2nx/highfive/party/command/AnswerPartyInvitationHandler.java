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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.PartyInvitation;
import app.l2nx.highfive.party.PartyJoined;
import app.l2nx.highfive.party.PartyRules;
import app.l2nx.highfive.party.view.PartyInvitationAnswered;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class AnswerPartyInvitationHandler implements ContextCommandHandler<Player, AnswerPartyInvitation> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player invited, AnswerPartyInvitation command) {
        final ReceivedRequest<PartyInvitation> received =
                PlayerRequests.take(invited, PartyInvitation.class, command.answer() == PartyAnswer.ACCEPTED);
        if (received == null) {
            return;
        }
        final Player inviter = received.from();
        if (command.answer() == PartyAnswer.ACCEPTED) {
            accept(inviter, invited, received.request());
            return;
        }
        inviter.tell(new PartyInvitationAnswered(command.answer(), null));
        if (command.answer() == PartyAnswer.REFUSES_ALL) {
            inviter.tell(MessageShown.builder(
                            MessageKey.C1_IS_SET_TO_REFUSE_PARTY_REQUESTS_AND_CANNOT_RECEIVE_A_PARTY_REQUEST)
                    .player(invited.getAppearance().getVisibleName())
                    .build());
        }
    }

    private static void accept(Player inviter, Player invited, PartyInvitation invitation) {
        final ViewEvent refusal = invitation.stillHoldsFor(inviter.getParty())
                ? PartyRules.refusal(inviter, invited)
                : MessageShown.of(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
        if (refusal != null) {
            inviter.tell(new PartyInvitationAnswered(PartyAnswer.DECLINED, null));
            inviter.tell(refusal);
            // The reason is said to the one who invites. Only a full party means the same to both.
            if (refusal == PartyRules.FULL) {
                invited.tell(refusal);
            } else {
                invited.tell(ServerText.INVITATION_NO_LONGER_VALID);
            }
            return;
        }
        final Party party = inviter.isInParty() ? inviter.getParty() : new Party(inviter, invitation.distribution());
        inviter.setParty(party);
        inviter.tell(new PartyInvitationAnswered(PartyAnswer.ACCEPTED, party.getDistributionType()));
        invited.joinParty(party);
        DomainEvents.publish(new PartyJoined(invited, inviter));
    }
}
