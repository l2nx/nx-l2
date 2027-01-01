/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.residence.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.SeedOfDestruction;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.residence.view.SeedsShown;
import app.l2nx.highfive.residence.view.SeedsShown.Entrance;
import app.l2nx.highfive.residence.view.SeedsShown.Seed;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ShowSeedsHandler implements ContextCommandHandler<Player, ShowSeeds> {
    private final SeedOfDestruction seedOfDestruction;
    private final SeedOfInfinity seedOfInfinity;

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
                        .stage(seedOfDestruction.stage())
                        .build(),
                Entrance.builder()
                        .seed(Seed.INFINITY)
                        .x(-213_770)
                        .y(210_760)
                        .z(4_400)
                        .stage(seedOfInfinity.stage())
                        .build())));
    }
}
