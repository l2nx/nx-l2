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

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CreatureSay;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;

/**
 * <p>
 * Format: (c) d
 * <ul>
 * <li>d: Unknown</li>
 * </ul>
 * </p>
 * @author -Wooden-, TempyIncursion
 */
public class RequestPetitionCancel extends ClientPacket {
    @Override
    protected void readImpl() {}

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (PetitionManager.getInstance().isPlayerInConsultation(player)) {
            if (player.isGM()) {
                PetitionManager.getInstance().endActivePetition(player);
            } else {
                player.sendPacket(SystemMessageId.YOUR_PETITION_IS_BEING_PROCESSED);
            }
        } else {
            if (PetitionManager.getInstance().isPlayerPetitionPending(player)) {
                if (PetitionManager.getInstance().cancelActivePetition(player)) {
                    final int numRemaining = PlayerConfig.MAX_PETITIONS_PER_PLAYER
                            - PetitionManager.getInstance().getPlayerTotalPetitionCount(player);
                    final SystemMessage sm = new SystemMessage(
                            SystemMessageId.THE_PETITION_WAS_CANCELED_YOU_MAY_SUBMIT_S1_MORE_PETITION_S_TODAY);
                    sm.addString(String.valueOf(numRemaining));
                    player.sendPacket(sm);

                    // Notify all GMs that the player's pending petition has been cancelled.
                    final String msgContent = player.getName() + " has canceled a pending petition.";
                    GmListTable.getInstance()
                            .getAllGms(true)
                            .forEach(gm -> gm.sendPacket(
                                    new CreatureSay(player, ChatType.HERO_VOICE, "Petition System", msgContent)));
                } else {
                    player.sendPacket(SystemMessageId.FAILED_TO_CANCEL_PETITION_PLEASE_TRY_AGAIN_LATER);
                }
            } else {
                player.sendPacket(SystemMessageId.YOU_HAVE_NOT_SUBMITTED_A_PETITION);
            }
        }
    }
}
