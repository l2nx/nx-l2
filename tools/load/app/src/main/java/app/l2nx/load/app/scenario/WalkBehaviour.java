/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.time.Duration;
import java.util.Optional;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/** Walks inside a ring and does nothing else; several times a second it is a player who walks with the keys. */
@RequiredArgsConstructor
final class WalkBehaviour implements LoadBehaviour {
    private final Position center;
    private final int radius;
    private final Duration every;

    @Override
    public Optional<ActionSchedule> schedule() {
        return Optional.of(ActionSchedule.builder()
                .interval(every)
                .jitter(every.dividedBy(3))
                .build());
    }

    @Override
    public Intent next(LoadBotView bot, RandomGenerator random) {
        return new MoveTo(BattleBehaviour.inTheRing(center, radius, bot.position(), random));
    }
}
