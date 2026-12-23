/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.Targets;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.recipe.WorkshopWindows;
import app.l2nx.highfive.recipe.Workshops;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowWorkshopHandler implements ContextCommandHandler<Player, ShowWorkshop> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowWorkshop command) {
        final WorldObject master = command.masterHandle() == ShowWorkshop.THE_SELECTED
                ? player.getTarget()
                : World.findObject(command.masterHandle());
        if (player.isAlikeDead()
                || !(master instanceof Player crafter)
                || !Targets.mayName(player, crafter)
                || !Workshops.isOpenFor(player, crafter)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        WorkshopWindows.show(player, crafter);
    }
}
