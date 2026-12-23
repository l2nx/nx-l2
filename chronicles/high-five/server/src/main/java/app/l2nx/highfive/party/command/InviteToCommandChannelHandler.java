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
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.party.CommandChannelInvitation;
import app.l2nx.highfive.party.CommandChannelRules;
import app.l2nx.highfive.party.view.ChannelInvited;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class InviteToCommandChannelHandler implements ContextCommandHandler<Player, InviteToCommandChannel> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, InviteToCommandChannel command) {
        final Player other = World.getPlayer(command.name());
        if (other == null) {
            player.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
            return;
        }
        final ViewEvent refusal = CommandChannelRules.refusal(player, other);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        // The leader of a party speaks for it.
        final Player invited = other.getParty().getLeader();
        if (!PlayerRequests.ask(player, invited, new CommandChannelInvitation())) {
            return;
        }
        invited.tell(MessageShown.builder(MessageKey.C1_IS_INVITING_YOU_TO_A_COMMAND_CHANNEL_DO_YOU_ACCEPT)
                .text(player.getName())
                .build());
        invited.tell(new ChannelInvited(player.getName()));
        player.tell(ServerTextShown.builder(ServerText.INVITED_TO_COMMAND_CHANNEL)
                .text(invited.getName())
                .build());
    }
}
