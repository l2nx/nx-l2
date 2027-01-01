/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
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
        if ((other == null) || HiddenGameMasters.isHiddenFrom(other, player)) {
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
