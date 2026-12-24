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
package app.l2nx.highfive.duel.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.duel.DuelChallenge;
import app.l2nx.highfive.duel.DuelRefusals;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.duel.Duels.DuelRefusal;
import app.l2nx.highfive.duel.view.DuelAsked;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ChallengeToDuelHandler implements ContextCommandHandler<Player, ChallengeToDuel> {
    static final int MAX_DISTANCE = 250;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ChallengeToDuel command) {
        final Player opponent = World.getPlayer(command.opponent());
        if ((opponent == null) || (opponent == player)) {
            player.tell(MessageKey.THERE_IS_NO_OPPONENT_TO_RECEIVE_YOUR_CHALLENGE_FOR_A_DUEL);
            return;
        }
        if (Duels.refusalOf(player) != null) {
            player.tell(MessageKey.YOU_ARE_UNABLE_TO_REQUEST_A_DUEL_AT_THIS_TIME);
            return;
        }
        final DuelRefusal refusal = Duels.refusalOf(opponent);
        if (refusal != null) {
            player.tell(DuelRefusals.message(refusal, opponent));
        } else if (!player.isInsideRadius2D(opponent, MAX_DISTANCE)) {
            player.tell(DuelRefusals.tooFarAway(opponent));
        } else if (command.party()) {
            challengeParty(player, opponent);
        } else if (PlayerRequests.ask(player, opponent, new DuelChallenge(false))) {
            opponent.tell(new DuelAsked(player.getName(), false));
            player.tell(MessageShown.builder(MessageKey.C1_HAS_BEEN_CHALLENGED_TO_A_DUEL)
                    .text(opponent.getName())
                    .build());
            opponent.tell(MessageShown.builder(MessageKey.C1_HAS_CHALLENGED_YOU_TO_A_DUEL)
                    .text(player.getName())
                    .build());
        }
    }

    /** Any member of a party can be named, its leader is asked. */
    private static void challengeParty(Player player, Player named) {
        final Party own = player.getParty();
        final Party other = named.getParty();
        if ((own == null) || !own.isLeader(player)) {
            player.tell(ServerText.DUEL_NEEDS_PARTY_LEADER);
        } else if (other == null) {
            player.tell(
                    MessageKey
                            .SINCE_THE_PERSON_YOU_CHALLENGED_IS_NOT_CURRENTLY_IN_A_PARTY_THEY_CANNOT_DUEL_AGAINST_YOUR_PARTY);
        } else if (own.containsPlayer(named)) {
            player.tell(ServerText.DUEL_WITH_OWN_PARTY);
        } else if (!isReady(own)) {
            player.tell(ServerText.PARTY_NOT_READY_FOR_DUEL);
        } else if (!isReady(other)) {
            player.tell(MessageKey.THE_OPPOSING_PARTY_IS_CURRENTLY_UNABLE_TO_ACCEPT_A_CHALLENGE_TO_A_DUEL);
        } else if (PlayerRequests.ask(player, other.getLeader(), new DuelChallenge(true))) {
            other.getLeader().tell(new DuelAsked(player.getName(), true));
            player.tell(MessageShown.builder(MessageKey.C1_S_PARTY_HAS_BEEN_CHALLENGED_TO_A_DUEL)
                    .text(other.getLeader().getName())
                    .build());
            named.tell(MessageShown.builder(MessageKey.C1_S_PARTY_HAS_CHALLENGED_YOUR_PARTY_TO_A_DUEL)
                    .text(player.getName())
                    .build());
        }
    }

    private static boolean isReady(Party party) {
        return party.getMembers().stream().allMatch(member -> Duels.refusalOf(member) == null);
    }
}
