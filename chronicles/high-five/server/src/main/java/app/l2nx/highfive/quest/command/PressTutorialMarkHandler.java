/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerPressTutorialMark;
import app.l2nx.highfive.quest.Tutorials;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class PressTutorialMarkHandler implements ContextCommandHandler<Player, PressTutorialMark> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, PressTutorialMark command) {
        Tutorials.tell(player, "QM:" + command.number());
        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_PRESS_TUTORIAL_MARK, player)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(new OnPlayerPressTutorialMark(player, command.number()), player);
        }
    }
}
