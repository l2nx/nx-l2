/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ChangePartyLeaderHandler implements ContextCommandHandler<Player, ChangePartyLeader> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ChangePartyLeader command) {
        final Party party = player.getParty();
        if (party == null) {
            return;
        }
        final Player next = party.getPlayerByName(command.name());
        if (!party.isLeader(player)) {
            if (next != null) {
                player.tell(MessageKey.ONLY_THE_LEADER_OF_THE_PARTY_CAN_TRANSFER_PARTY_LEADERSHIP_TO_ANOTHER_PLAYER);
            }
            return;
        }
        if (next == null) {
            player.tell(MessageKey.YOU_MAY_ONLY_TRANSFER_PARTY_LEADERSHIP_TO_ANOTHER_MEMBER_OF_THE_PARTY);
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHANGE)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        party.setLeader(next);
    }
}
