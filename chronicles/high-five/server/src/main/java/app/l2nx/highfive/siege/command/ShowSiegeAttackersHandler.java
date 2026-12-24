/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.siege.SiegeWindows;
import org.springframework.stereotype.Component;

@Component
class ShowSiegeAttackersHandler implements ContextCommandHandler<Player, ShowSiegeAttackers> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowSiegeAttackers command) {
        final int residenceId = command.residenceId();
        final Castle castle = CastleManager.getInstance().getCastleById(residenceId);
        final SiegableHall hall =
                (castle == null) ? CHSiegeManager.getInstance().getSiegableHall(residenceId) : null;
        if (castle != null) {
            player.tell(SiegeWindows.attackers(residenceId, castle.getSiege().getAttackerClans()));
        } else if (hall != null) {
            player.tell(SiegeWindows.attackers(residenceId, hall.getSiege().getAttackerClans()));
        }
    }
}
