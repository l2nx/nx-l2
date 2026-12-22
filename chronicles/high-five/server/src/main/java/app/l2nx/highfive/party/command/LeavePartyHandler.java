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
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.minigame.UndergroundColiseum;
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
            player.sendMessage("You can't leave the party when you are in Underground Coliseum.");
            return;
        }
        if (party.isInDimensionalRift() && !party.getDimensionalRift().isRevivedAtWaitingRoom(player)) {
            player.sendMessage("You can't exit party when you are in Dimensional Rift.");
            return;
        }
        party.removePartyMember(player, PartyMessageType.LEFT);
        PartyMatchRoomList.getInstance().leaveRoom(player);
    }
}
