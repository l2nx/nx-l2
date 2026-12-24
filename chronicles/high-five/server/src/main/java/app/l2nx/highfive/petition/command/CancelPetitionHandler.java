/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
        } else if (!petitions.cancelActivePetition(player)) {
            player.tell(MessageKey.FAILED_TO_CANCEL_PETITION_PLEASE_TRY_AGAIN_LATER);
        } else {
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
