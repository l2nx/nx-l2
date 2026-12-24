/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ListGameMastersHandler implements ContextCommandHandler<Player, ListGameMasters> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ListGameMasters command) {
        final GmListTable gameMasters = GmListTable.getInstance();
        if (!gameMasters.isGmOnline(player.isGM())) {
            player.tell(
                    MessageKey
                            .THERE_ARE_NO_GMS_CURRENTLY_VISIBLE_IN_THE_PUBLIC_LIST_AS_THEY_MAY_BE_PERFORMING_OTHER_FUNCTIONS_AT_THE_MOMENT);
            return;
        }
        player.tell(MessageKey.GM_LIST);
        for (String name : gameMasters.getAllGmNames(player.isGM())) {
            player.tell(MessageShown.builder(MessageKey.GM_C1).text(name).build());
        }
    }
}
