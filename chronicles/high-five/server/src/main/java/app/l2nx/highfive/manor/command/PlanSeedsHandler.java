/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.manor.ManorPlans;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class PlanSeedsHandler implements ContextCommandHandler<Player, PlanSeeds> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, PlanSeeds command) {
        final List<SeedProduction> plan = command.lines().stream()
                .filter(line -> line.count() > 0)
                .map(line -> new SeedProduction(line.seedId(), line.count(), line.price(), line.count()))
                .toList();
        if (!ManorPlans.mayChange(player, command.castleId())
                || !CastleManorManager.getInstance().setNextSeedProduction(plan, command.castleId())) {
            player.tell(ActionCancelled.INSTANCE);
        }
    }
}
