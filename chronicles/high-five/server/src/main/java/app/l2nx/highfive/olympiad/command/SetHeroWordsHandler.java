/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class SetHeroWordsHandler implements ContextCommandHandler<Player, SetHeroWords> {
    private static final int MAX_LENGTH = 300;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SetHeroWords command) {
        if (Ranks.isHero(player)
                && ((command.words() == null) || (command.words().length() <= MAX_LENGTH))) {
            Hero.getInstance().setHeroMessage(player, command.words());
        }
    }
}
