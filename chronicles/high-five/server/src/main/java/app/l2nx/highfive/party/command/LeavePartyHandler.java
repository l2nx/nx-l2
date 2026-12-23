/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.party.PartyLeft;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class LeavePartyHandler implements ContextCommandHandler<Player, LeaveParty> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, LeaveParty command) {
        final Party party = player.getParty();
        if (party == null) {
            return;
        }
        if (UndergroundColiseum.isFighting(player)) {
            player.tell(ServerText.CANNOT_LEAVE_PARTY_IN_COLISEUM);
            return;
        }
        if (party.isInDimensionalRift() && !party.getDimensionalRift().isRevivedAtWaitingRoom(player)) {
            player.tell(ServerText.CANNOT_LEAVE_PARTY_IN_RIFT);
            return;
        }
        party.removePartyMember(player, PartyMessageType.LEFT);
        DomainEvents.publish(new PartyLeft(player));
    }
}
