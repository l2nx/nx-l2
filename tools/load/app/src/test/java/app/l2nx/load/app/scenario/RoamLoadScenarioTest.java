/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.seed.place.HuntingPlaces;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.model.Position;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class RoamLoadScenarioTest {
    @Test
    void next_shouldNeverOrderAWalkToWhereTheLoadBotStands() {
        final FakeBot bot = new FakeBot(HuntingPlaces.of(0).walks().getFirst());
        final var roam = new RoamLoadScenario().behaviour(bot);
        final SplittableRandom random = new SplittableRandom(1);

        for (int i = 0; i < 1_000; i++) {
            if (roam.next(bot, random) instanceof MoveTo(Position destination)) {
                assertThat(destination).isNotEqualTo(bot.position);
                bot.position = destination;
            }
        }
    }
}
