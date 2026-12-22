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
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class DismissPartyMemberHandler implements ContextCommandHandler<Player, DismissPartyMember> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player leader, DismissPartyMember command) {
        final Party party = leader.getParty();
        if ((party == null) || !party.isLeader(leader)) {
            return;
        }
        if (UndergroundColiseum.isFighting(leader)) {
            leader.sendMessage("You can't dismiss party member when you are in Underground Coliseum.");
            return;
        }
        if (party.isInDimensionalRift() && !party.getDimensionalRift().isRevivedAtWaitingRoom(leader)) {
            leader.sendMessage("You can't dismiss party member when you are in Dimensional Rift.");
            return;
        }
        party.removePartyMember(command.name(), PartyMessageType.EXPELLED);
    }
}
