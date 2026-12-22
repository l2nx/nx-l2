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
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelAskStart;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;

/**
 * Format:(ch) Sd
 * @author -Wooden-
 */
public class RequestDuelStart extends ClientPacket {
    private String player;
    private int partyDuel;

    @Override
    protected void readImpl() {
        player = readString();
        partyDuel = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final Player targetChar = World.getPlayer(this.player);
        if (targetChar == null) {
            player.sendPacket(SystemMessageId.THERE_IS_NO_OPPONENT_TO_RECEIVE_YOUR_CHALLENGE_FOR_A_DUEL);
            return;
        }

        if (player == targetChar) {
            player.sendPacket(SystemMessageId.THERE_IS_NO_OPPONENT_TO_RECEIVE_YOUR_CHALLENGE_FOR_A_DUEL);
            return;
        }

        // Check if duel is possible.
        if (Duels.refusalOf(player) != null) {
            player.sendPacket(SystemMessageId.YOU_ARE_UNABLE_TO_REQUEST_A_DUEL_AT_THIS_TIME);
            return;
        }

        final DuelRefusal refusal = Duels.refusalOf(targetChar);
        if (refusal != null) {
            player.sendPacket(new SystemMessage(messageOf(refusal)).addPcName(targetChar));
            return;
        }
        // Players may not be too far apart.
        if (!player.isInsideRadius2D(targetChar, 250)) {
            final SystemMessage msg =
                    new SystemMessage(SystemMessageId.C1_CANNOT_RECEIVE_A_DUEL_CHALLENGE_BECAUSE_C1_IS_TOO_FAR_AWAY);
            msg.addString(targetChar.getName());
            player.sendPacket(msg);
            return;
        }

        // Duel is a party duel.
        if (partyDuel == 1) {
            // Player must be in a party & the party leader.
            final Party party = player.getParty();
            if (!player.isInParty() || !party.isLeader(player)) {
                player.sendMessage("You have to be the leader of a party in order to request a party duel.");
                return;
            }
            // Target must be in a party.
            else if (!targetChar.isInParty()) {
                player.sendPacket(
                        SystemMessageId
                                .SINCE_THE_PERSON_YOU_CHALLENGED_IS_NOT_CURRENTLY_IN_A_PARTY_THEY_CANNOT_DUEL_AGAINST_YOUR_PARTY);
                return;
            }
            // Target may not be of the same party.
            else if (party.containsPlayer(targetChar)) {
                player.sendMessage("This player is a member of your own party.");
                return;
            }

            // Check if every player is ready for a duel.
            try (ScratchBuffers.Snapshot<Player> groupMembers = ScratchBuffers.empty()) {
                party.collectMembers(groupMembers);
                for (Player temp : groupMembers) {
                    if (Duels.refusalOf(temp) != null) {
                        player.sendMessage("Not all the members of your party are ready for a duel.");
                        return;
                    }
                }
            }

            Player partyLeader = null; // snatch party leader of targetChar's party
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                targetChar.getParty().collectMembers(members);
                for (Player temp : members) {
                    if (partyLeader == null) {
                        partyLeader = temp;
                    }

                    if (Duels.refusalOf(temp) != null) {
                        player.sendPacket(
                                SystemMessageId.THE_OPPOSING_PARTY_IS_CURRENTLY_UNABLE_TO_ACCEPT_A_CHALLENGE_TO_A_DUEL);
                        return;
                    }
                }
            }

            // Send request to targetChar's party leader.
            if (partyLeader != null) {
                if (!partyLeader.isProcessingRequest()) {
                    player.onTransactionRequest(partyLeader, RequestKind.PARTY_DUEL);
                    partyLeader.sendPacket(new ExDuelAskStart(player.getName(), partyDuel));
                    SystemMessage msg = new SystemMessage(SystemMessageId.C1_S_PARTY_HAS_BEEN_CHALLENGED_TO_A_DUEL);
                    msg.addString(partyLeader.getName());
                    player.sendPacket(msg);

                    msg = new SystemMessage(SystemMessageId.C1_S_PARTY_HAS_CHALLENGED_YOUR_PARTY_TO_A_DUEL);
                    msg.addString(player.getName());
                    targetChar.sendPacket(msg);
                } else {
                    final SystemMessage msg =
                            new SystemMessage(SystemMessageId.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER);
                    msg.addString(partyLeader.getName());
                    player.sendPacket(msg);
                }
            }
        } else
        // 1vs1 duel
        {
            if (!targetChar.isProcessingRequest()) {
                player.onTransactionRequest(targetChar, RequestKind.DUEL);
                targetChar.sendPacket(new ExDuelAskStart(player.getName(), partyDuel));
                SystemMessage msg = new SystemMessage(SystemMessageId.C1_HAS_BEEN_CHALLENGED_TO_A_DUEL);
                msg.addString(targetChar.getName());
                player.sendPacket(msg);

                msg = new SystemMessage(SystemMessageId.C1_HAS_CHALLENGED_YOU_TO_A_DUEL);
                msg.addString(player.getName());
                targetChar.sendPacket(msg);
            } else {
                final SystemMessage msg =
                        new SystemMessage(SystemMessageId.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER);
                msg.addString(targetChar.getName());
                player.sendPacket(msg);
            }
        }
    }

    private static SystemMessageId messageOf(DuelRefusal refusal) {
        return switch (refusal) {
            case IN_BATTLE -> SystemMessageId.C1_CANNOT_DUEL_BECAUSE_C1_IS_CURRENTLY_ENGAGED_IN_BATTLE;
            case HP_OR_MP_BELOW_HALF -> SystemMessageId.C1_CANNOT_DUEL_BECAUSE_C1_S_HP_OR_MP_IS_BELOW_50;
            case ALREADY_IN_A_DUEL -> SystemMessageId.C1_CANNOT_DUEL_BECAUSE_C1_IS_ALREADY_ENGAGED_IN_A_DUEL;
            case IN_THE_OLYMPIAD -> SystemMessageId.C1_CANNOT_DUEL_BECAUSE_C1_IS_PARTICIPATING_IN_THE_OLYMPIAD;
            case HOLDS_A_CURSED_WEAPON -> SystemMessageId.C1_CANNOT_DUEL_BECAUSE_C1_IS_IN_A_CHAOTIC_STATE;
            case IN_A_PRIVATE_STORE ->
                SystemMessageId.C1_CANNOT_DUEL_BECAUSE_C1_IS_CURRENTLY_ENGAGED_IN_A_PRIVATE_STORE_OR_MANUFACTURE;
            case RIDING -> SystemMessageId.C1_CANNOT_DUEL_BECAUSE_C1_IS_CURRENTLY_RIDING_A_BOAT_STEED_OR_STRIDER;
            case FISHING -> SystemMessageId.C1_CANNOT_DUEL_BECAUSE_C1_IS_CURRENTLY_FISHING;
            case PROHIBITED_AREA ->
                SystemMessageId
                        .C1_CANNOT_MAKE_A_CHALLENGE_TO_A_DUEL_BECAUSE_C1_IS_CURRENTLY_IN_A_DUEL_PROHIBITED_AREA_PEACEFUL_ZONE_SEVEN_SIGNS_ZONE_NEAR_WATER_RESTART_PROHIBITED_AREA;
        };
    }
}
