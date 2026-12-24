/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.sevensigns.SevenSignsWindows;
import org.springframework.stereotype.Component;

@Component
class ShowSevenSignsHandler implements ContextCommandHandler<Player, ShowSevenSigns> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowSevenSigns command) {
        switch (command.page()) {
            case STANDINGS -> player.tell(SevenSignsWindows.standings(player));
            case FESTIVALS -> player.tell(SevenSignsWindows.festivals());
            case SEALS -> player.tell(SevenSignsWindows.seals());
            case FORECAST -> {
                // The seals are given once the competition is over: there is nothing to foretell.
                final SevenSigns signs = SevenSigns.getInstance();
                if (!signs.isSealValidationPeriod() && !signs.isCompResultsPeriod()) {
                    player.tell(SevenSignsWindows.forecast());
                }
            }
        }
    }
}
