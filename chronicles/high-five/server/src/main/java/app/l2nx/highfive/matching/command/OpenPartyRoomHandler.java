/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OpenPartyRoomHandler implements ContextCommandHandler<Player, OpenPartyRoom> {
    private final MatchingRooms rooms;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, OpenPartyRoom command) {
        final Party party = player.getParty();
        if ((rooms.roomOf(player) != null)
                || ((party != null) && !party.isLeader(player))
                || !command.settings().isPossible()) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        rooms.open(player, command.settings());
    }
}
