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
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class CancelPetitionHandler implements ContextCommandHandler<Player, CancelPetition> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, CancelPetition command) {
        final PetitionManager petitions = PetitionManager.getInstance();
        if (petitions.isPlayerInConsultation(player)) {
            if (player.isGM()) {
                petitions.endActivePetition(player);
            } else {
                player.tell(MessageKey.YOUR_PETITION_IS_BEING_PROCESSED);
            }
        } else if (!petitions.isPlayerPetitionPending(player)) {
            player.tell(MessageKey.YOU_HAVE_NOT_SUBMITTED_A_PETITION);
        } else {
            petitions.cancelActivePetition(player);
            final int left = PlayerConfig.MAX_PETITIONS_PER_PLAYER - petitions.getPlayerTotalPetitionCount(player);
            player.tell(
                    MessageShown.builder(MessageKey.THE_PETITION_WAS_CANCELED_YOU_MAY_SUBMIT_S1_MORE_PETITION_S_TODAY)
                            .text(String.valueOf(left))
                            .build());
            final String notice = player.getName() + " has canceled a pending petition.";
            GmListTable.getInstance()
                    .getAllGms(true)
                    .forEach(gm -> ChatService.notice(gm, ChatType.HERO_VOICE, "Petition System", notice));
        }
    }
}
