/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.AcceptRaise;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.intent.ReviveAtRestartPoint;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class MarchBehaviourTest {
    private static final Position CAMP = at(0);
    private static final Position FRONT = at(4_500);
    private static final Position INSIDE = at(6_000);
    private static final Intent HEADQUARTERS = new UseSkill(247);

    /** Longer than anybody lies there, 40 s. */
    private static final int A_MINUTE = 120;

    /** 120 units a second and two steps a second, as the fake load bot walks. */
    private static final int UNITS_PER_STEP = 60;

    private final SplittableRandom random = new SplittableRandom(1);
    private final FakeBot bot = new FakeBot(CAMP);
    private final Ground around = (here, _) -> here;
    private final LoadBehaviour part = new WalkBehaviour(around, Duration.ofMillis(500));
    private boolean open = true;
    private LoadBehaviour assault = LoadBehaviour.idle();
    private final MarchBehaviour march =
            MarchBehaviour.attacker(List.of(FRONT, INSIDE), HEADQUARTERS, () -> open, () -> assault, part);

    @Nested
    class Next {
        @Test
        void next_shouldWalkInLegs_andSetOutOnceTheTimeForTheLastIsOver() {
            assertThat(step()).isEqualTo(new MoveTo(at(MarchBehaviour.LEG)));
            assertThat(stepsUntilTheNext()).isEqualTo(MarchBehaviour.LEG / UNITS_PER_STEP);
            assertThat(bot.position).isEqualTo(FRONT);
            assertThat(stepsUntilTheNext()).isEqualTo((FRONT.x() - MarchBehaviour.LEG) / UNITS_PER_STEP);
            assertThat(step()).as("the errand is done").isEqualTo(new MoveTo(INSIDE));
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
        void next_shouldDoItsErrandOnce_atTheFront() {
            open = false;
            final List<Intent> actual = steps(1_000);

            assertThat(actual).filteredOn(HEADQUARTERS::equals).hasSize(1);
            assertThat(actual.getLast()).isNull();
        }

        @Test
        void next_shouldWalkOnAndDoItsErrandAgain_whenTheServerRefusesIt() {
            open = false;
            while (!HEADQUARTERS.equals(step())) {}
            bot.waiting.add(IntentKind.USE_SKILL);
            assertThat(steps(10)).as("no answer yet").containsOnlyNulls();

            bot.waiting.clear();
            bot.failed.put(IntentKind.USE_SKILL, 1L);

            assertThat(steps(3)).containsExactly(new MoveTo(FRONT), HEADQUARTERS, null);
            assertThat(steps(1_000)).as("the second was not refused").containsOnlyNulls();
        }

        @Test
        void next_shouldGoOnWithoutIt_whenTheServerRefusesItAgainAndAgain() {
            final List<Intent> actual = new ArrayList<>();
            for (int i = 0; i < 1_000; i++) {
                final Intent intent = step();
                actual.add(intent);
                if (HEADQUARTERS.equals(intent)) {
                    bot.failed.merge(IntentKind.USE_SKILL, 1L, Long::sum);
                }
            }

            assertThat(actual).filteredOn(HEADQUARTERS::equals).hasSize(12);
            assertThat(actual.getLast()).isEqualTo(new MoveTo(INSIDE));
        }

        @Test
        void next_shouldStrikeTheGate_untilTheWayIsOpen() {
            open = false;
            final Intent blow = new Attack(7);
            assault = new LoadBehaviour() {
                @Override
                public Optional<ActionSchedule> schedule() {
                    return part.schedule();
                }

                @Override
                public Intent next(LoadBotView view, RandomGenerator generator) {
                    return blow;
                }
            };

            assertThat(steps(1_000).getLast()).isEqualTo(blow);
            open = true;
            assertThat(step()).isEqualTo(new MoveTo(INSIDE));
        }
    }

    @Nested
    class Death {
        @Test
        void dead_shouldLieThere_thenComeBackAtTheHeadquarters_andWalkInAgain() {
            steps(1_000);
            bot.dead = true;

            assertThat(steps(20)).as("ten seconds").containsOnlyNulls();
            assertThat(steps(A_MINUTE)).contains(new ReviveAtRestartPoint(ReviveAtRestartPoint.Point.HEADQUARTERS));
            bot.dead = false;
            bot.position = FRONT;

            assertThat(step()).isEqualTo(new MoveTo(INSIDE));
        }

        @Test
        void dead_shouldDoItsErrandAfterwards_whenItDiedBeforeTheAnswer() {
            open = false;
            while (!HEADQUARTERS.equals(step())) {}
            bot.dead = true;
            step();
            bot.dead = false;

            assertThat(steps(3)).contains(HEADQUARTERS);
        }

        @Test
        void dead_shouldAcceptARaise_andGoOnWhereItLies() {
            steps(1_000);
            bot.dead = true;
            step();
            bot.raiseOffered = true;

            assertThat(step()).isEqualTo(new AcceptRaise());
            bot.waiting.add(IntentKind.ACCEPT_RAISE);
            assertThat(step()).as("the server has not answered yet").isNull();
            bot.dead = false;
            bot.raiseOffered = false;

            assertThat(step()).as("a walk of its part").isEqualTo(new MoveTo(INSIDE));
        }

        @Test
        void dead_shouldGetUpInPlace_whenTheServerLetsNobodyGoToTheHeadquarters() {
            steps(1_000);
            bot.dead = true;
            assertThat(steps(20 + A_MINUTE))
                    .contains(new ReviveAtRestartPoint(ReviveAtRestartPoint.Point.HEADQUARTERS));
            bot.failed.put(IntentKind.REVIVE_AT_RESTART_POINT, 1L);

            assertThat(step()).isEqualTo(new ResurrectInPlace());
        }

        @Test
        void dead_shouldGetUpInPlace_whenItDefends() {
            final MarchBehaviour defender = MarchBehaviour.defender(part);
            bot.dead = true;

            final List<Intent> actual = new ArrayList<>();
            for (int i = 0; i < 20 + A_MINUTE; i++) {
                actual.add(defender.next(bot, random));
            }

            assertThat(actual).contains(new ResurrectInPlace()).noneMatch(ReviveAtRestartPoint.class::isInstance);
        }
    }

    private List<Intent> steps(int count) {
        final List<Intent> intents = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            intents.add(step());
        }
        return intents;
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
