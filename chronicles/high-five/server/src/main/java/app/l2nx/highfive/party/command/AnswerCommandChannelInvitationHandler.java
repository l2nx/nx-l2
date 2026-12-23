/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.party.CommandChannelInvitation;
import app.l2nx.highfive.party.CommandChannelRules;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class AnswerCommandChannelInvitationHandler implements ContextCommandHandler<Player, AnswerCommandChannelInvitation> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AnswerCommandChannelInvitation command) {
        final ReceivedRequest<CommandChannelInvitation> received =
                PlayerRequests.take(player, CommandChannelInvitation.class, command.accepted());
        if (received == null) {
            return;
        }
        final Player inviter = received.from();
        if (!command.accepted()) {
            inviter.tell(ServerText.COMMAND_CHANNEL_DECLINED);
            return;
        }
        final Party party = player.getParty();
        if ((party == null) || !party.isLeader(player) || (CommandChannelRules.refusal(inviter, player) != null)) {
            inviter.tell(ServerText.COMMAND_CHANNEL_DECLINED);
            player.tell(ServerText.INVITATION_NO_LONGER_VALID);
            return;
        }
        CommandChannelRules.join(inviter, party);
    }
}
