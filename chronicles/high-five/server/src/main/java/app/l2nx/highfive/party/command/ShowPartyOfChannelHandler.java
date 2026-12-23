/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.party.ChannelWindows;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowPartyOfChannelHandler implements ContextCommandHandler<Player, ShowPartyOfChannel> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ShowPartyOfChannel command) {
        final Player leader = World.getPlayer(command.leaderHandle());
        final Party own = player.getParty();
        final Party shown = leader == null ? null : leader.getParty();
        if ((own != null)
                && (shown != null)
                && own.isInCommandChannel()
                && (shown.getCommandChannel() == own.getCommandChannel())) {
            player.tell(ChannelWindows.members(shown));
        }
    }
}
