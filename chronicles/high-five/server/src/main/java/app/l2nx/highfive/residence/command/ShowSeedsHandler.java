/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.SeedOfDestructionManager;
import app.l2nx.highfive.managers.SeedOfInfinityManager;
import app.l2nx.highfive.residence.view.SeedsShown;
import app.l2nx.highfive.residence.view.SeedsShown.Entrance;
import app.l2nx.highfive.residence.view.SeedsShown.Seed;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class ShowSeedsHandler implements ContextCommandHandler<Player, ShowSeeds> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowSeeds command) {
        player.tell(new SeedsShown(List.of(
                Entrance.builder()
                        .seed(Seed.DESTRUCTION)
                        .x(-246_857)
                        .y(251_960)
                        .z(4_331)
                        .stage(SeedOfDestructionManager.getInstance().getSoDState())
                        .build(),
                Entrance.builder()
                        .seed(Seed.INFINITY)
                        .x(-213_770)
                        .y(210_760)
                        .z(4_400)
                        .stage(SeedOfInfinityManager.getCurrentStage())
                        .build())));
    }
}
