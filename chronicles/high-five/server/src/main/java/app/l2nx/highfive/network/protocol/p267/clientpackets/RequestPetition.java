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

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;

/**
 * <p>
 * Format: (c) Sd
 * <ul>
 * <li>S: content</li>
 * <li>d: type</li>
 * </ul>
 * </p>
 * @author -Wooden-, TempyIncursion
 */
public class RequestPetition extends ClientPacket {
    private String content;
    private int type; // 1 = on : 0 = off;

    @Override
    protected void readImpl() {
        content = readString();
        type = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if ((type <= 0) || (type >= 10)) {
            return;
        }

        if (!GmListTable.getInstance().isGmOnline(false)) {
            player.tell(
                    MessageKey
                            .THERE_ARE_NO_GMS_CURRENTLY_VISIBLE_IN_THE_PUBLIC_LIST_AS_THEY_MAY_BE_PERFORMING_OTHER_FUNCTIONS_AT_THE_MOMENT);
            return;
        }

        if (!PetitionManager.getInstance().isPetitioningAllowed()) {
            player.tell(
                    MessageKey.THE_GAME_CLIENT_ENCOUNTERED_AN_ERROR_AND_WAS_UNABLE_TO_CONNECT_TO_THE_PETITION_SERVER);
            return;
        }

        if (PetitionManager.getInstance().isPlayerPetitionPending(player)) {
            player.tell(MessageKey.YOU_MAY_ONLY_SUBMIT_ONE_PETITION_ACTIVE_AT_A_TIME);
            return;
        }

        if (PetitionManager.getInstance().getPendingPetitionCount() == PlayerConfig.MAX_PETITIONS_PENDING) {
            player.tell(MessageKey.THE_PETITION_SYSTEM_IS_CURRENTLY_UNAVAILABLE_PLEASE_TRY_AGAIN_LATER);
            return;
        }

        final int totalPetitions = PetitionManager.getInstance().getPlayerTotalPetitionCount(player) + 1;
        if (totalPetitions > PlayerConfig.MAX_PETITIONS_PER_PLAYER) {
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey
                            .WE_HAVE_RECEIVED_S1_PETITIONS_FROM_YOU_TODAY_AND_THAT_IS_THE_MAXIMUM_THAT_YOU_CAN_SUBMIT_IN_ONE_DAY_YOU_CANNOT_SUBMIT_ANY_MORE_PETITIONS);
            sm.number(totalPetitions);
            player.tell(sm.build());
            return;
        }

        if (content.length() > 255) {
            player.tell(MessageKey.PETITIONS_CANNOT_EXCEED_255_CHARACTERS);
            return;
        }

        final int petitionId = PetitionManager.getInstance().submitPetition(player, content, type);
        MessageShownBuilder sm =
                MessageShown.builder(MessageKey.YOUR_PETITION_APPLICATION_HAS_BEEN_ACCEPTED_N_RECEIPT_NO_IS_S1);
        sm.number(petitionId);
        player.tell(sm.build());

        sm = MessageShown.builder(
                MessageKey.YOU_HAVE_SUBMITTED_S1_PETITION_S_N_YOU_MAY_SUBMIT_S2_MORE_PETITION_S_TODAY);
        sm.number(totalPetitions);
        sm.number(PlayerConfig.MAX_PETITIONS_PER_PLAYER - totalPetitions);
        player.tell(sm.build());

        sm = MessageShown.builder(MessageKey.THERE_ARE_S1_PETITIONS_CURRENTLY_ON_THE_WAITING_LIST);
        sm.number(PetitionManager.getInstance().getPendingPetitionCount());
        player.tell(sm.build());
    }
}
