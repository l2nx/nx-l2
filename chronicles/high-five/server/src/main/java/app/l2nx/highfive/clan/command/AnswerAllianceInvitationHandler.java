/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.AllianceInvitation;
import app.l2nx.highfive.clan.Alliances;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class AnswerAllianceInvitationHandler implements ContextCommandHandler<Player, AnswerAllianceInvitation> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AnswerAllianceInvitation command) {
        final ReceivedRequest<AllianceInvitation> received =
                PlayerRequests.take(player, AllianceInvitation.class, command.accepted());
        if (received == null) {
            return;
        }
        final Player inviter = received.from();
        if (!command.accepted()) {
            player.tell(MessageKey.NO_RESPONSE_YOUR_ENTRANCE_TO_THE_ALLIANCE_HAS_BEEN_CANCELLED);
            inviter.tell(MessageKey.NO_RESPONSE_INVITATION_TO_JOIN_AN_ALLIANCE_HAS_BEEN_CANCELLED);
            return;
        }
        // Either clan may have changed since the question.
        if (!Alliances.join(player, inviter)) {
            player.tell(ServerText.INVITATION_NO_LONGER_VALID);
            return;
        }
        player.tell(MessageKey.YOU_HAVE_ACCEPTED_THE_ALLIANCE);
        inviter.tell(ServerTextShown.builder(ServerText.CLAN_JOINED_ALLIANCE)
                .text(player.getClan().getName())
                .build());
    }
}
