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
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ProposePartyDistributionHandler implements ContextCommandHandler<Player, ProposePartyDistribution> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ProposePartyDistribution command) {
        final Party party = player.getParty();
        if ((party != null)
                && party.isLeader(player)
                && (command.distribution() != null)
                && (command.distribution() != party.getDistributionType())) {
            if (!player.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
                player.tell(ServerText.DOING_THAT_TOO_FAST);
                return;
            }
            party.requestLootChange(command.distribution());
        }
    }
}
