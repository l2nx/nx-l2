/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.scenario.LoadBehaviour;
import java.time.Duration;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class MarchBehaviourTest {
    private static final Position CAMP = at(0);
    private static final Position FRONT = at(4_500);
    private static final Position INSIDE = at(6_000);

    /** 120 units a second and two steps a second, as the fake load bot walks. */
    private static final int UNITS_PER_STEP = 60;

    private final SplittableRandom random = new SplittableRandom(1);
    private final FakeBot bot = new FakeBot(CAMP);
    private final Ground around = (here, _) -> here;
    private final LoadBehaviour part = new WalkBehaviour(around, Duration.ofMillis(500));
    private boolean open = true;
    private final MarchBehaviour march = new MarchBehaviour(List.of(FRONT, INSIDE), () -> open, part);

    @Nested
    class Next {
        @Test
        void next_shouldWalkInLegs_andSetOutOnceTheTimeForTheLastIsOver() {
            assertThat(step()).isEqualTo(new MoveTo(at(MarchBehaviour.LEG)));
            assertThat(stepsUntilTheNext()).isEqualTo(MarchBehaviour.LEG / UNITS_PER_STEP);
            assertThat(bot.position).isEqualTo(FRONT);
            assertThat(stepsUntilTheNext()).isEqualTo((FRONT.x() - MarchBehaviour.LEG) / UNITS_PER_STEP);
            assertThat(bot.position).isEqualTo(INSIDE);
        }

        @Test
        void next_shouldWaitAtTheLastStopButOne_untilTheWayIsOpen() {
            open = false;
            for (int i = 0; i < 1_000; i++) {
                step();
            }
            assertThat(bot.position).isEqualTo(FRONT);

            open = true;

            assertThat(step()).isEqualTo(new MoveTo(INSIDE));
        }

        @Test
        void next_shouldPlayItsPart_onceItIsThere() {
            for (int i = 0; i < 1_000; i++) {
                step();
            }

            assertThat(step()).as("a walk of the part, every step").isEqualTo(new MoveTo(INSIDE));
            assertThat(step()).isEqualTo(new MoveTo(INSIDE));
        }

        @Test
        void next_shouldAskAgain_whenTheServerRefusedTheWalk() {
            step();
            bot.failed.put(IntentKind.MOVE_TO, 1L);

            assertThat(step()).isEqualTo(new MoveTo(at(MarchBehaviour.LEG)));
        }

        @Test
        void next_shouldGetUpAndGoOn_whenItDiesOnTheWay() {
            step();
            bot.dead = true;
            assertThat(step()).isEqualTo(new ResurrectInPlace());
            bot.waiting.add(IntentKind.RESURRECT_IN_PLACE);
            assertThat(step()).as("the server has not answered yet").isNull();
            bot.dead = false;
            bot.position = at(1_000);

            assertThat(step()).isEqualTo(new MoveTo(at(1_000 + MarchBehaviour.LEG)));
        }
    }

    private int stepsUntilTheNext() {
        for (int steps = 1; ; steps++) {
            if (step() != null) {
                return steps;
            }
        }
    }

    private Intent step() {
        final Intent intent = march.next(bot, random);
        if (intent instanceof MoveTo move) {
            bot.position = move.destination();
        }
        return intent;
    }

    private static Position at(int x) {
        return Position.builder().x(x).y(0).z(0).build();
    }
}
