/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.recipe.WorkshopWindows;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import org.springframework.stereotype.Component;

@Component
class ShowWorkshopCraftHandler implements ContextCommandHandler<Player, ShowWorkshopCraft> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowWorkshopCraft command) {
        final Player master = World.getPlayer(command.masterHandle());
        if ((master != null) && (PrivateStores.kindOf(master) == PrivateStoreType.MANUFACTURE)) {
            WorkshopWindows.showCraft(player, master, command.recipeId());
        } else {
            player.tell(ActionCancelled.INSTANCE);
        }
    }
}
