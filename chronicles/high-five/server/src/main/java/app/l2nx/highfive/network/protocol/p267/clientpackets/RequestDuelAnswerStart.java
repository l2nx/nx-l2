/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.duel.DuelChallenge;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.duel.Duels.DuelRefusal;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import java.util.ArrayList;
import java.util.List;

/**
 * Format:(ch) ddd
 * @author -Wooden-
 */
public class RequestDuelAnswerStart extends ClientPacket {
    private int response;

    @Override
    protected void readImpl() {
        // What kind of duel it is the challenge says, not the answer.
        readInt();
        readInt();
        response = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final ReceivedRequest<DuelChallenge> received = PlayerRequests.take(player, DuelChallenge.class, response == 1);
        if (received == null) {
            return;
        }

        final Player requestor = received.from();
        final boolean partyDuel = received.request().partyDuel();

        final MessageShown refusal = response == 1 ? refusalOf(requestor, player, partyDuel) : null;
        if (refusal != null) {
            player.tell(refusal);
            requestor.tell(refusal);
        } else if (response == 1) {
            final MessageShownBuilder msg1;
            final MessageShownBuilder msg2;
            if (partyDuel) {
                msg1 = MessageShown.builder(
                        MessageKey
                                .YOU_HAVE_ACCEPTED_C1_S_CHALLENGE_TO_A_PARTY_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS);
                msg1.text(requestor.getName());

                msg2 = MessageShown.builder(
                        MessageKey
                                .S1_HAS_ACCEPTED_YOUR_CHALLENGE_TO_DUEL_AGAINST_THEIR_PARTY_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS);
                msg2.text(player.getName());
            } else {
                msg1 = MessageShown.builder(
                        MessageKey.YOU_HAVE_ACCEPTED_C1_S_CHALLENGE_A_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS);
                msg1.text(requestor.getName());

                msg2 = MessageShown.builder(
                        MessageKey.C1_HAS_ACCEPTED_YOUR_CHALLENGE_TO_A_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS);
                msg2.text(player.getName());
            }

            player.tell(msg1.build());
            requestor.tell(msg2.build());

            DuelManager.getInstance().addDuel(requestor, player, partyDuel ? 1 : 0);
        } else if (response == -1) {
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey.C1_IS_SET_TO_REFUSE_DUEL_REQUESTS_AND_CANNOT_RECEIVE_A_DUEL_REQUEST);
            sm.player(player.getAppearance().getVisibleName());
            requestor.tell(sm.build());
        } else {
            MessageShownBuilder msg = null;
            if (partyDuel) {
                msg = MessageShown.builder(MessageKey.THE_OPPOSING_PARTY_HAS_DECLINED_YOUR_CHALLENGE_TO_A_DUEL);
            } else {
                msg = MessageShown.builder(MessageKey.C1_HAS_DECLINED_YOUR_CHALLENGE_TO_A_DUEL);
                msg.player(player.getAppearance().getVisibleName());
            }

            requestor.tell(msg.build());
        }
    }

    /**
     * The challenge was checked when it was made; a fight or a store may have begun since.
     *
     * @return {@code null} when the duel can start
     */
    private static MessageShown refusalOf(Player requestor, Player player, boolean partyDuel) {
        if (partyDuel && !leadTwoParties(requestor, player)) {
            return MessageShown.of(MessageKey.YOU_ARE_UNABLE_TO_REQUEST_A_DUEL_AT_THIS_TIME);
        }
        // A party is challenged through any of its members, so its leader may be anywhere.
        if (!partyDuel && !requestor.isInsideRadius2D(player, RequestDuelStart.MAX_DISTANCE)) {
            return RequestDuelStart.tooFarAway(player);
        }

        final List<Player> duelists = new ArrayList<>();
        for (Player side : List.of(requestor, player)) {
            duelists.addAll(partyDuel ? side.getParty().getMembers() : List.of(side));
        }
        for (Player duelist : duelists) {
            final DuelRefusal refusal = Duels.refusalOf(duelist);
            if (refusal != null) {
                return MessageShown.builder(RequestDuelStart.messageOf(refusal))
                        .player(duelist.getAppearance().getVisibleName())
                        .build();
            }
        }
        return null;
    }

    /** A party may have changed since the challenge. */
    private static boolean leadTwoParties(Player requestor, Player player) {
        final Party challengers = requestor.getParty();
        final Party challenged = player.getParty();
        return (challengers != null)
                && (challenged != null)
                && challengers.isLeader(requestor)
                && challenged.isLeader(player);
    }
}
