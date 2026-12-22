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

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.duel.Duels.DuelRefusal;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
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

        final boolean partyDuel = player.getActiveRequester(RequestKind.PARTY_DUEL) != null;
        final Player requestor = player.getActiveRequester(partyDuel ? RequestKind.PARTY_DUEL : RequestKind.DUEL);
        if (requestor == null) {
            return;
        }

        final SystemMessage refusal = response == 1 ? refusalOf(requestor, player, partyDuel) : null;
        if (refusal != null) {
            player.sendPacket(refusal);
            requestor.sendPacket(refusal);
        } else if (response == 1) {
            final SystemMessage msg1;
            final SystemMessage msg2;
            if (partyDuel) {
                msg1 = new SystemMessage(
                        SystemMessageId
                                .YOU_HAVE_ACCEPTED_C1_S_CHALLENGE_TO_A_PARTY_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS);
                msg1.addString(requestor.getName());

                msg2 = new SystemMessage(
                        SystemMessageId
                                .S1_HAS_ACCEPTED_YOUR_CHALLENGE_TO_DUEL_AGAINST_THEIR_PARTY_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS);
                msg2.addString(player.getName());
            } else {
                msg1 = new SystemMessage(
                        SystemMessageId.YOU_HAVE_ACCEPTED_C1_S_CHALLENGE_A_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS);
                msg1.addString(requestor.getName());

                msg2 = new SystemMessage(
                        SystemMessageId.C1_HAS_ACCEPTED_YOUR_CHALLENGE_TO_A_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS);
                msg2.addString(player.getName());
            }

            player.sendPacket(msg1);
            requestor.sendPacket(msg2);

            DuelManager.getInstance().addDuel(requestor, player, partyDuel ? 1 : 0);
        } else if (response == -1) {
            final SystemMessage sm = new SystemMessage(
                    SystemMessageId.C1_IS_SET_TO_REFUSE_DUEL_REQUESTS_AND_CANNOT_RECEIVE_A_DUEL_REQUEST);
            sm.addPcName(player);
            requestor.sendPacket(sm);
        } else {
            SystemMessage msg = null;
            if (partyDuel) {
                msg = new SystemMessage(SystemMessageId.THE_OPPOSING_PARTY_HAS_DECLINED_YOUR_CHALLENGE_TO_A_DUEL);
            } else {
                msg = new SystemMessage(SystemMessageId.C1_HAS_DECLINED_YOUR_CHALLENGE_TO_A_DUEL);
                msg.addPcName(player);
            }

            requestor.sendPacket(msg);
        }

        player.setActiveRequester(null);
        requestor.onTransactionResponse();
    }

    /**
     * The challenge was checked when it was made; a fight or a store may have begun since.
     *
     * @return {@code null} when the duel can start
     */
    private static SystemMessage refusalOf(Player requestor, Player player, boolean partyDuel) {
        if (partyDuel && !leadTwoParties(requestor, player)) {
            return new SystemMessage(SystemMessageId.YOU_ARE_UNABLE_TO_REQUEST_A_DUEL_AT_THIS_TIME);
        }

        final List<Player> duelists = new ArrayList<>();
        for (Player side : List.of(requestor, player)) {
            duelists.addAll(partyDuel ? side.getParty().getMembers() : List.of(side));
        }
        for (Player duelist : duelists) {
            final DuelRefusal refusal = Duels.refusalOf(duelist);
            if (refusal != null) {
                return new SystemMessage(RequestDuelStart.messageOf(refusal)).addPcName(duelist);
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
