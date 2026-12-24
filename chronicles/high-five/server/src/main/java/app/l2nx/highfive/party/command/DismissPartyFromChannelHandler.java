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
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class DismissPartyFromChannelHandler implements ContextCommandHandler<Player, DismissPartyFromChannel> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, DismissPartyFromChannel command) {
        final Player other = World.getPlayer(command.name());
        final Party own = player.getParty();
        final Party dismissed = other == null ? null : other.getParty();
        if ((own == null)
                || (dismissed == null)
                || (dismissed == own)
                || !own.isInCommandChannel()
                || !own.getCommandChannel().isLeader(player)
                || (dismissed.getCommandChannel() != own.getCommandChannel())) {
            player.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
            return;
        }
        own.getCommandChannel().removeParty(dismissed);
        dismissed.tell(MessageShown.of(MessageKey.YOU_WERE_DISMISSED_FROM_THE_COMMAND_CHANNEL));
        // With one party left there is no channel.
        if (own.isInCommandChannel()) {
            own.getCommandChannel()
                    .tell(MessageShown.builder(MessageKey.C1_S_PARTY_HAS_BEEN_DISMISSED_FROM_THE_COMMAND_CHANNEL)
                            .text(dismissed.getLeader().getName())
                            .build());
        }
    }
}
