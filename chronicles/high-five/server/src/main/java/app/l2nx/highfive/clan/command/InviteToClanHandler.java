/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.ClanInvitation;
import app.l2nx.highfive.clan.ClanRules;
import app.l2nx.highfive.clan.view.ClanInvited;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.Clan.SubPledge;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class InviteToClanHandler implements ContextCommandHandler<Player, InviteToClan> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, InviteToClan command) {
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }
        final Player target = World.getPlayer(command.targetHandle());
        if (target == null) {
            player.tell(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
            return;
        }
        if (ClanRules.mayInvite(player, target, command.subunit())
                && PlayerRequests.ask(player, target, new ClanInvitation(command.subunit()))) {
            final SubPledge subunit = clan.getSubPledge(command.subunit());
            target.tell(new ClanInvited(
                    player.getObjectId(),
                    player.getName(),
                    clan.getName(),
                    command.subunit(),
                    subunit == null ? null : subunit.getName()));
        }
    }
}
