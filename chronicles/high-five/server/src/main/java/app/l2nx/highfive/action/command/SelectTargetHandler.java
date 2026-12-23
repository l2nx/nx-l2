/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.Targets;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

/**
 * Unlike a click it has no interval of its own: a client sends it within milliseconds of a click, and the packet limit
 * bounds it. Nor does it end the protection after a teleport: a client also selects by itself, before the player acts.
 */
@Component
class SelectTargetHandler implements ContextCommandHandler<Player, SelectTarget> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SelectTarget command) {
        final WorldObject object = Targets.clickable(player, command.handle());
        if (object == null) {
            return;
        }
        // An item would be picked up, and a servitor selected twice opens its window.
        if (!(object instanceof Damageable) || (object == player.getTarget())) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        object.onAction(player, false);
    }
}
