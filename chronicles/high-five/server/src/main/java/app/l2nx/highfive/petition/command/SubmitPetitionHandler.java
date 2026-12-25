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
package app.l2nx.highfive.petition.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.petition.PetitionSettings;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class SubmitPetitionHandler implements ContextCommandHandler<Player, SubmitPetition> {
    private static final int LAST_TYPE = 9;
    private static final int MAX_LENGTH = 255;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SubmitPetition command) {
        final int type = command.type();
        if ((type <= 0) || (type > LAST_TYPE)) {
            return;
        }
        final PetitionManager petitions = PetitionManager.getInstance();
        final int today = petitions.getPlayerTotalPetitionCount(player) + 1;
        final PetitionSettings settings = GameSettings.PETITION.get();
        if (!GmListTable.getInstance().isGmOnline(false)) {
            player.tell(
                    MessageKey
                            .THERE_ARE_NO_GMS_CURRENTLY_VISIBLE_IN_THE_PUBLIC_LIST_AS_THEY_MAY_BE_PERFORMING_OTHER_FUNCTIONS_AT_THE_MOMENT);
        } else if (!petitions.isPetitioningAllowed()) {
            player.tell(
                    MessageKey.THE_GAME_CLIENT_ENCOUNTERED_AN_ERROR_AND_WAS_UNABLE_TO_CONNECT_TO_THE_PETITION_SERVER);
        } else if (petitions.isPlayerPetitionPending(player)) {
            player.tell(MessageKey.YOU_MAY_ONLY_SUBMIT_ONE_PETITION_ACTIVE_AT_A_TIME);
        } else if (petitions.getPendingPetitionCount() >= settings.waiting()) {
            player.tell(MessageKey.THE_PETITION_SYSTEM_IS_CURRENTLY_UNAVAILABLE_PLEASE_TRY_AGAIN_LATER);
        } else if (today > settings.perDay()) {
            player.tell(MessageShown.builder(
                            MessageKey
                                    .WE_HAVE_RECEIVED_S1_PETITIONS_FROM_YOU_TODAY_AND_THAT_IS_THE_MAXIMUM_THAT_YOU_CAN_SUBMIT_IN_ONE_DAY_YOU_CANNOT_SUBMIT_ANY_MORE_PETITIONS)
                    .number(today)
                    .build());
        } else if (command.text().length() > MAX_LENGTH) {
            player.tell(MessageKey.PETITIONS_CANNOT_EXCEED_255_CHARACTERS);
        } else {
            final int receipt = petitions.submitPetition(player, command.text(), type);
            player.tell(MessageShown.builder(MessageKey.YOUR_PETITION_APPLICATION_HAS_BEEN_ACCEPTED_N_RECEIPT_NO_IS_S1)
                    .number(receipt)
                    .build());
            player.tell(MessageShown.builder(
                            MessageKey.YOU_HAVE_SUBMITTED_S1_PETITION_S_N_YOU_MAY_SUBMIT_S2_MORE_PETITION_S_TODAY)
                    .number(today)
                    .number(settings.perDay() - today)
                    .build());
            player.tell(MessageShown.builder(MessageKey.THERE_ARE_S1_PETITIONS_CURRENTLY_ON_THE_WAITING_LIST)
                    .number(petitions.getPendingPetitionCount())
                    .build());
        }
    }
}
