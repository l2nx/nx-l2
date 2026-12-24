/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.Targets;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ClickObjectHandler implements ContextCommandHandler<Player, ClickObject> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ClickObject command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.PLAYER_ACTION)) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        final WorldObject object = Targets.clickable(player, command.handle());
        if (object == null) {
            return;
        }

        player.onActionRequest();
        if (!command.shift()) {
            object.onAction(player);
        } else if (showsItsData(player, object)) {
            object.onActionShift(player);
        } else {
            object.onAction(player, false);
        }
    }

    private static boolean showsItsData(Player player, WorldObject object) {
        return player.isGM() || (object.isNpc() && NpcConfig.ALT_GAME_VIEWNPC && !object.isFakePlayer());
    }
}
