/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.app.seed.model.CharacterPlan;
import app.l2nx.load.app.seed.place.HuntingPlaces;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.intent.Say;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.LoadScenario;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.time.Duration;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

@Component
public final class RoamLoadScenario implements LoadScenario {
    public static final String ID = "load-roam";

    static final Duration ACTION_INTERVAL = Duration.ofSeconds(2);
    static final Duration ACTION_JITTER = Duration.ofMillis(500);
    static final double SAY_SHARE = 0.25;
    static final String SAY_TEXT = "Roaming around";

    private static final Set<IntentKind> REQUIRES =
            Collections.unmodifiableSet(EnumSet.of(IntentKind.MOVE_TO, IntentKind.SAY, IntentKind.RESURRECT_IN_PLACE));
    private static final ActionSchedule SCHEDULE = ActionSchedule.builder()
            .interval(ACTION_INTERVAL)
            .jitter(ACTION_JITTER)
            .build();

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Set<IntentKind> requires() {
        return REQUIRES;
    }

    @Override
    public int characterSlot() {
        return CharacterPlan.HUNTING.slot();
    }

    @Override
    public LoadBehaviour behaviour(LoadBotView bot) {
        return new Roam(HuntingPlaces.of(bot.identity().index()).walks());
    }

    private record Roam(List<Position> walks) implements LoadBehaviour {
        @Override
        public Optional<ActionSchedule> schedule() {
            return Optional.of(SCHEDULE);
        }

        @Override
        public Intent next(LoadBotView bot, RandomGenerator random) {
            // The monsters of the place kill whoever does not fight back.
            if (bot.dead()) {
                return bot.waiting(IntentKind.RESURRECT_IN_PLACE) ? null : new ResurrectInPlace();
            }
            if (random.nextDouble() < SAY_SHARE) {
                return new Say(SAY_TEXT);
            }
            return new MoveTo(anotherPlace(bot.position(), random));
        }

        /** The server answers an order to the place a character stands on with a stop, so it would count as a timeout. */
        private Position anotherPlace(Position here, RandomGenerator random) {
            final int drawn = random.nextInt(walks.size());
            final Position place = walks.get(drawn);
            return place.x() == here.x() && place.y() == here.y() ? walks.get((drawn + 1) % walks.size()) : place;
        }
    }
}
