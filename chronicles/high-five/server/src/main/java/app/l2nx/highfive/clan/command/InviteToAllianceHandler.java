/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.AllianceInvitation;
import app.l2nx.highfive.clan.Alliances;
import app.l2nx.highfive.clan.view.AllianceInvited;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class InviteToAllianceHandler implements ContextCommandHandler<Player, InviteToAlliance> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, InviteToAlliance command) {
        final Player target = World.getPlayer(command.targetHandle());
        if (target == null) {
            player.tell(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
            return;
        }
        if (!Alliances.mayInvite(player, target) || !PlayerRequests.ask(player, target, new AllianceInvitation())) {
            return;
        }
        final String alliance = player.getClan().getAllyName();
        target.tell(MessageShown.builder(MessageKey.S1_LEADER_S2_HAS_REQUESTED_AN_ALLIANCE)
                .text(alliance)
                .text(player.getName())
                .build());
        target.tell(new AllianceInvited(player.getObjectId(), player.getName(), alliance));
    }
}
