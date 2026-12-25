/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

import app.l2nx.load.bot.intent.AcceptInvitation;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.intent.EnterWorld;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.Login;
import app.l2nx.load.bot.intent.Logout;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.Say;
import app.l2nx.load.bot.intent.SelectCharacter;
import app.l2nx.load.bot.intent.SelectServer;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.bot.observation.CastStarted;
import app.l2nx.load.bot.observation.ClanShown;
import app.l2nx.load.bot.observation.Died;
import app.l2nx.load.bot.observation.Entered;
import app.l2nx.load.bot.observation.Invited;
import app.l2nx.load.bot.observation.ObjectGone;
import app.l2nx.load.bot.observation.ObjectMoved;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.bot.observation.PartyClosed;
import app.l2nx.load.bot.observation.PartyMemberLeft;
import app.l2nx.load.bot.observation.PartyMemberShown;
import app.l2nx.load.bot.observation.Revived;
import app.l2nx.load.bot.observation.StatusChanged;
import app.l2nx.load.injection.InjectionProfile;
import app.l2nx.load.injection.RunTimeline;
import app.l2nx.load.latency.LatencyRecorder;
import app.l2nx.load.protocol.ClientProtocol;
import app.l2nx.load.protocol.ClientSession;
import app.l2nx.load.protocol.FakeProtocol;
import app.l2nx.load.protocol.SessionListener;
import app.l2nx.load.report.model.IntentStats;
import app.l2nx.load.report.model.KnownNearestStats;
import app.l2nx.load.report.model.ServerListStats;
import app.l2nx.load.report.model.StepStats;
import app.l2nx.load.scenario.FakeScenario;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.LoadScenario;
import app.l2nx.load.scenario.model.ActionSchedule;
import app.l2nx.load.scenario.model.MeasuredPhase;
import io.netty.channel.EventLoop;
import io.netty.channel.IoHandlerFactory;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.concurrent.MockTicker;
import io.netty.util.concurrent.Ticker;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class LoadBotTest {
    private static final Duration INTERVAL = Duration.ofMillis(100);
    private static final Duration WARM_UP = Duration.ofSeconds(1);
    private static final Duration RAMP = Duration.ofSeconds(1);
    private static final Duration STEADY = Duration.ofSeconds(5);
    private static final long STEADY_INTENTS = STEADY.toMillis() / INTERVAL.toMillis();
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration DEFAULT_LIFECYCLE_TIMEOUT = Duration.ofSeconds(30);
    // The warm-up holds the first ten scenario intents, so this one and its neighbours fall in the steady window.
    private static final int STEADY_ORDINAL = 20;

    @Nested
    class Lifecycle {
        @Test
        void start_shouldSendLifecycleIntentsInOrder_whenProtocolWalksTheLifecycle() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runFor(Duration.ofMillis(50));

            assertThat(bot.state()).isEqualTo(LoadBotState.IN_GAME);
            assertThat(harness.session().sent().subList(0, 4))
                    .containsExactly(
                            Login.builder().account("load0").password("secret").build(),
                            new SelectServer(),
                            new SelectCharacter(2),
                            new EnterWorld());
        }

        @Test
        void chooseServer_shouldWaitForTheEndOfTheRamp_whenTheCrowdEntersTogether() {
            // Shorter than the wait: standing on the server list is no silence of the server.
            final Harness harness = new Harness().ramp(RAMP).lifecycleTimeout(RAMP.dividedBy(2));
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO)
                    .measuredPhase(MeasuredPhase.RAMP)
                    .entersWithin(Duration.ofSeconds(1)));

            harness.runFor(RAMP.minusMillis(50));
            assertThat(bot.state()).isEqualTo(LoadBotState.SERVER_LIST);
            assertThat(harness.session().sent()).hasSize(1);

            harness.runFor(Duration.ofMillis(150));
            assertThat(bot.state()).isEqualTo(LoadBotState.IN_GAME);
            assertThat(harness.latencies
                            .stepStats()
                            .get(LoadBotState.SERVER_LIST)
                            .maxMillis())
                    .as("the step counts from the choice, not from the wait")
                    .isLessThan(100);
        }

        @Test
        void chooseServer_shouldSendNothing_whenTheSessionEndedDuringTheWait() {
            final Harness harness = new Harness().ramp(RAMP);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO)
                    .measuredPhase(MeasuredPhase.RAMP)
                    .entersWithin(Duration.ofSeconds(1)));
            harness.runFor(RAMP.dividedBy(2));

            harness.channel.eventLoop().execute(() -> harness.listener.stateChanged(LoadBotState.STOPPED));
            harness.runToEnd();

            assertThat(bot.stoppedOnError()).isTrue();
            assertThat(harness.session().sent()).hasSize(1);
        }

        @Test
        void stateChanged_shouldKeepTheConfiguredRate_whenInGameIsReportedAgain() {
            final Harness harness = new Harness();
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runUntil(harness.timeline.measuredStart() - TimeUnit.MILLISECONDS.toNanos(450));

            harness.channel.eventLoop().execute(() -> harness.listener.stateChanged(LoadBotState.IN_GAME));
            harness.runToEnd();

            assertThat(harness.latencies.sent(IntentKind.MOVE_TO))
                    .as("one action chain")
                    .isEqualTo(STEADY_INTENTS);
        }

        @Test
        void enterGame_shouldSendNoScenarioIntentAndLogOutOnTime_whenTheBehaviourHasNoSchedule() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO).idle());

            harness.runToEnd();

            assertThat(harness.session().sent())
                    .containsExactly(
                            Login.builder()
                                    .account(bot.identity().account())
                                    .password(bot.identity().password())
                                    .build(),
                            new SelectServer(),
                            new SelectCharacter(bot.identity().characterSlot()),
                            new EnterWorld(),
                            new Logout());
            assertThat(bot.stoppedOnError()).isFalse();
        }

        @Test
        void leave_shouldLogOutAndStopWithoutError_whenRampDownIsReached() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            final List<Intent> sent = harness.session().sent();
            assertThat(sent.getLast()).isEqualTo(new Logout());
            assertThat(bot.state()).isEqualTo(LoadBotState.STOPPED);
            assertThat(bot.stoppedOnError()).isFalse();
            assertThat(harness.stops).isEqualTo(1);
            assertThat(harness.session().open()).isFalse();
        }

        @Test
        void leave_shouldCloseWithoutLoggingIn_whenAGameBoundLoadBotIsStillConnecting() {
            final Harness harness = new Harness();
            harness.protocol.connectDelay(Duration.ofSeconds(7));
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            assertThat(bot.state()).isEqualTo(LoadBotState.STOPPED);
            assertThat(bot.stoppedOnError()).isFalse();
            assertThat(bot.reachedFinalState()).isFalse();
            assertThat(harness.session().sent()).isEmpty();
        }

        @Test
        void leave_shouldKeepWalkingToTheFinalState_whenItIsBeforeTheGameAndNotReachedYet() {
            final Harness harness = new Harness();
            harness.protocol.connectDelay(Duration.ofSeconds(7));
            final LoadBot bot =
                    harness.start(new FakeScenario(INTERVAL, Duration.ZERO).finalState(LoadBotState.SERVER_LIST));
            harness.runUntil(harness.timeline.end() + TimeUnit.MILLISECONDS.toNanos(100));
            assertThat(bot.state()).as("still connecting after its leave time").isEqualTo(LoadBotState.LOGIN_CONNECT);

            harness.runToEnd();

            assertThat(bot.reachedFinalState()).isTrue();
            assertThat(bot.stoppedOnError()).isFalse();
            assertThat(harness.session().sent())
                    .containsExactly(
                            Login.builder().account("load0").password("secret").build());
            assertThat(harness.session().open()).isFalse();
        }
    }

    @Nested
    class FinalState {
        static Stream<Arguments> lifecycleIntentsByFinalState() {
            return Stream.of(
                    Arguments.of(LoadBotState.LOGIN_AUTH, Set.of()),
                    Arguments.of(LoadBotState.SERVER_LIST, Set.of(IntentKind.LOGIN)),
                    Arguments.of(LoadBotState.GAME_CONNECT, Set.of(IntentKind.LOGIN, IntentKind.SELECT_SERVER)),
                    Arguments.of(LoadBotState.CHARACTER_SELECT, Set.of(IntentKind.LOGIN, IntentKind.SELECT_SERVER)),
                    Arguments.of(
                            LoadBotState.ENTERING,
                            Set.of(IntentKind.LOGIN, IntentKind.SELECT_SERVER, IntentKind.SELECT_CHARACTER)),
                    Arguments.of(
                            LoadBotState.IN_GAME,
                            Set.of(
                                    IntentKind.LOGIN,
                                    IntentKind.SELECT_SERVER,
                                    IntentKind.SELECT_CHARACTER,
                                    IntentKind.ENTER_WORLD,
                                    IntentKind.LOGOUT)));
        }

        @ParameterizedTest(name = "final state {0}")
        @MethodSource("lifecycleIntentsByFinalState")
        void lifecycleIntents_shouldNameTheIntentsUpToTheFinalState(LoadBotState finalState, Set<IntentKind> expected) {
            assertThat(LoadBot.lifecycleIntents(finalState)).containsExactlyInAnyOrderElementsOf(expected);
        }

        @ParameterizedTest(name = "final state {0}")
        @EnumSource(
                value = LoadBotState.class,
                names = {"LOGIN_CONNECT", "CLOSING", "STOPPED"})
        void lifecycleIntents_shouldReject_whenTheFinalStateMeasuresNothingOrEndsTheSession(LoadBotState finalState) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> LoadBot.lifecycleIntents(finalState))
                    .withMessageContaining(finalState.name());
        }

        @Test
        void constructor_shouldReject_whenTheScenarioStopsAtClosing() {
            final Harness harness = new Harness();
            final FakeScenario scenario = new FakeScenario(INTERVAL, Duration.ZERO).finalState(LoadBotState.CLOSING);

            assertThatIllegalArgumentException().isThrownBy(() -> harness.start(scenario));
        }

        @ParameterizedTest(name = "final state {0}")
        @EnumSource(
                value = LoadBotState.class,
                names = {"SERVER_LIST", "GAME_CONNECT", "CHARACTER_SELECT", "ENTERING"})
        void stateChanged_shouldCloseWithoutError_whenTheFinalStateBeforeTheGameIsReached(LoadBotState finalState) {
            final Harness harness = new Harness().ramp(RAMP);
            // Only the intents up to the final state: any other one would stop the load bot on an error.
            harness.protocol.capabilities(LoadBot.lifecycleIntents(finalState));
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO)
                    .measuredPhase(MeasuredPhase.RAMP)
                    .finalState(finalState));

            harness.runFor(Duration.ofMillis(50));

            assertThat(bot.state()).isEqualTo(LoadBotState.STOPPED);
            assertThat(bot.stoppedOnError()).isFalse();
            assertThat(harness.stops).isEqualTo(1);
            assertThat(harness.session().open()).isFalse();
            assertThat(harness.session().sent()).noneMatch(Logout.class::isInstance);
            assertThat(harness.latencies.stats().values())
                    .allSatisfy(stats ->
                            assertThat(stats.timeouts() + stats.errors()).isZero());
            assertThat(harness.latencies.stepStats())
                    .as("every state left on the way, not the final one")
                    .containsOnlyKeys(EnumSet.range(LoadBotState.LOGIN_CONNECT, previous(finalState)));
        }

        @Test
        void stateChanged_shouldCloseAtTheFinalState_whenTheAdapterSkipsIt() {
            final Harness harness = new Harness();
            // Held in LOGIN_CONNECT, so the test alone reports the next state.
            harness.protocol.connectDelay(Duration.ofSeconds(1));
            final LoadBot bot =
                    harness.start(new FakeScenario(INTERVAL, Duration.ZERO).finalState(LoadBotState.GAME_CONNECT));
            harness.runFor(Duration.ofMillis(10));

            harness.channel.eventLoop().execute(() -> harness.listener.stateChanged(LoadBotState.CHARACTER_SELECT));
            harness.runFor(Duration.ofMillis(1));

            assertThat(bot.state()).isEqualTo(LoadBotState.STOPPED);
            assertThat(bot.reachedFinalState()).isTrue();
            assertThat(bot.stoppedOnError()).isFalse();
            assertThat(harness.session().sent())
                    .as("no intent past the final state")
                    .isEmpty();
        }

        @Test
        void stateChanged_shouldNotCountAnError_whenStoppedIsReportedAfterTheLoadBotClosedOnItsFinalState() {
            final Harness harness = new Harness();
            final LoadBot bot =
                    harness.start(new FakeScenario(INTERVAL, Duration.ZERO).finalState(LoadBotState.GAME_CONNECT));
            harness.runFor(Duration.ofMillis(10));

            harness.channel.eventLoop().execute(() -> harness.listener.stateChanged(LoadBotState.STOPPED));
            harness.runToEnd();

            assertThat(bot.stoppedOnError()).isFalse();
            assertThat(harness.stops).isEqualTo(1);
        }
    }

    @Nested
    class ReachedFinalState {
        @ParameterizedTest(name = "final state {0}")
        @EnumSource(
                value = LoadBotState.class,
                names = {"SERVER_LIST", "GAME_CONNECT", "IN_GAME"})
        void reachedFinalState_shouldBeTrue_whenTheLoadBotReachedItsFinalState(LoadBotState finalState) {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO).finalState(finalState));

            harness.runToEnd();

            assertThat(bot.reachedFinalState()).isTrue();
            assertThat(bot.stoppedOnError()).isFalse();
        }

        @Test
        void reachedFinalState_shouldStayTrue_whenTheLoadBotFailsInTheGame() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runUntil(harness.timeline.measuredStart());

            harness.session().fail();
            harness.runToEnd();

            assertThat(bot.reachedFinalState()).isTrue();
            assertThat(bot.stoppedOnError()).isTrue();
        }

        @Test
        void reachedFinalState_shouldBeFalse_whenTheLoadBotStopsBeforeItsFinalState() {
            final Harness harness = new Harness();
            harness.protocol.failOnEnter(index -> true);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            assertThat(bot.reachedFinalState()).isFalse();
            assertThat(bot.stoppedOnError()).isTrue();
        }
    }

    @Nested
    class Steps {
        @Test
        void stateChanged_shouldRecordEveryStateLeftBeforeTheFinalOne_whenTheRampIsMeasured() {
            final Harness harness = new Harness().ramp(RAMP);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO).measuredPhase(MeasuredPhase.RAMP));

            harness.runToEnd();

            final Map<LoadBotState, StepStats> actual = harness.latencies.stepStats();
            assertThat(actual)
                    .as("no IN_GAME, CLOSING or STOPPED")
                    .containsOnlyKeys(EnumSet.range(LoadBotState.LOGIN_CONNECT, LoadBotState.ENTERING))
                    .allSatisfy((state, stats) -> assertThat(stats.count()).isEqualTo(1));
            assertThat(harness.latencies.stats())
                    .as("the lifecycle intents of the arrival, neither actions nor the logout")
                    .containsOnlyKeys(
                            IntentKind.LOGIN,
                            IntentKind.SELECT_SERVER,
                            IntentKind.SELECT_CHARACTER,
                            IntentKind.ENTER_WORLD);
            assertThat(harness.latencies.stats().get(IntentKind.LOGIN).acknowledged())
                    .isEqualTo(1);
        }

        @Test
        void stateChanged_shouldRecordTheWholeArrival_whenTheConnectStallsPastTheRamp() {
            final Harness harness = new Harness().ramp(RAMP);
            harness.protocol.connectDelay(Duration.ofSeconds(2));
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO).measuredPhase(MeasuredPhase.RAMP));

            harness.runToEnd();

            final Map<LoadBotState, StepStats> actual = harness.latencies.stepStats();
            assertThat(actual)
                    .as("its intended start lies in the ramp: the later states count too")
                    .containsOnlyKeys(EnumSet.range(LoadBotState.LOGIN_CONNECT, LoadBotState.ENTERING));
            assertThat(actual.get(LoadBotState.LOGIN_CONNECT).maxMillis()).isBetween(1_999.0, 2_002.0);
            assertThat(harness.latencies.stats().get(IntentKind.LOGIN).acknowledged())
                    .as("intended after the ramp")
                    .isEqualTo(1);
        }

        @Test
        void stateChanged_shouldMeasureFromTheIntendedStart_whenTheEventLoopStallsBeforeTheConnect() {
            final Harness harness = new Harness().ramp(RAMP);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO).measuredPhase(MeasuredPhase.RAMP));

            harness.ticker.advance(2, TimeUnit.SECONDS);
            harness.runToEnd();

            final StepStats actual = harness.latencies.stepStats().get(LoadBotState.LOGIN_CONNECT);
            assertThat(actual.count()).isEqualTo(1);
            assertThat(actual.maxMillis()).isBetween(1_999.0, 2_002.0);
        }

        @Test
        void stateChanged_shouldRecordNoArrival_whenTheEventLoopStallsTheRampLifecycleIntoTheSteadyWindow() {
            final Harness harness = new Harness().ramp(RAMP);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.ticker.advance(RAMP.plus(WARM_UP).plusSeconds(1).toNanos(), TimeUnit.NANOSECONDS);
            harness.runToEnd();

            assertThat(harness.latencies.stepStats())
                    .as("the intended start lies in the ramp")
                    .isEmpty();
            assertThat(harness.latencies.sent(IntentKind.LOGIN)).isZero();
            assertThat(harness.latencies.sent(IntentKind.ENTER_WORLD)).isZero();
        }

        @Test
        void stateChanged_shouldRecordNoStep_whenTheLifecycleRunsBeforeTheSteadyWindow() {
            final Harness harness = new Harness();
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            assertThat(harness.latencies.stepStats()).isEmpty();
            assertThat(harness.latencies.sent(IntentKind.MOVE_TO)).isEqualTo(STEADY_INTENTS);
        }
    }

    @Nested
    class Latency {
        @Test
        void acknowledged_shouldIncludeTheStall_whenServerStallsForTwoSeconds() {
            final Harness harness = new Harness();
            harness.protocol.ackDelay(Duration.ofMillis(10));
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            final long stallFrom = harness.timeline.measuredStart() + TimeUnit.SECONDS.toNanos(1);
            harness.protocol.stall(stallFrom, stallFrom + TimeUnit.SECONDS.toNanos(2));

            harness.runToEnd();

            final IntentStats actual = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(actual.sent()).as("open rate: no wait for answers").isEqualTo(STEADY_INTENTS);
            assertThat(actual.acknowledged()).isEqualTo(STEADY_INTENTS);
            assertThat(actual.maxMillis()).isBetween(1_890.0, 2_010.0);
            assertThat(actual.p50Millis()).isBetween(9.0, 12.0);
        }

        @Test
        void acknowledged_shouldMeasureFromIntendedTime_whenEventLoopStallsForTwoSeconds() {
            final Harness harness = new Harness();
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runUntil(harness.timeline.measuredStart() + TimeUnit.SECONDS.toNanos(1));

            harness.ticker.advance(2, TimeUnit.SECONDS);
            harness.runToEnd();

            final IntentStats actual = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(actual.sent())
                    .as("late actions keep their intended times")
                    .isEqualTo(STEADY_INTENTS);
            assertThat(actual.maxMillis()).isBetween(1_890.0, 2_010.0);
        }
    }

    @Nested
    class SteadyWindow {
        @Test
        void send_shouldRecordOnlyIntentsIntendedInTheSteadyWindow() {
            final Harness harness = new Harness();
            harness.start(new FakeScenario(INTERVAL, Duration.ofMillis(30)));

            harness.runToEnd();

            final long moves = harness.session().sent().stream()
                    .filter(MoveTo.class::isInstance)
                    .count();
            assertThat(moves).as("warm-up moves are sent too").isGreaterThan(STEADY_INTENTS);
            assertThat(harness.latencies.stats()).containsOnlyKeys(IntentKind.MOVE_TO);
            assertThat(harness.latencies.sent(IntentKind.MOVE_TO)).isBetween(STEADY_INTENTS - 1, STEADY_INTENTS + 1);
        }
    }

    @Nested
    class LifecycleDeadline {
        @Test
        void lifecycleExpired_shouldRecordAStepTimeoutAndStopOnError_whenTheServerGoesSilentInTheMeasuredRamp() {
            final Harness harness = new Harness().ramp(RAMP).lifecycleTimeout(Duration.ofSeconds(2));
            harness.protocol.connectDelay(Duration.ofMinutes(1));
            final LoadBot bot = harness.start(
                    new FakeScenario(INTERVAL, Duration.ZERO).measuredPhase(MeasuredPhase.RAMP), Duration.ofSeconds(1));

            harness.runToEnd();

            assertThat(bot.stoppedOnError()).isTrue();
            assertThat(bot.reachedFinalState()).isFalse();
            assertThat(harness.stops).isEqualTo(1);
            final StepStats actual = harness.latencies.stepStats().get(LoadBotState.LOGIN_CONNECT);
            assertThat(actual.timeouts()).isEqualTo(1);
            assertThat(actual.count()).isEqualTo(1);
            assertThat(actual.maxMillis()).isCloseTo(2_000.0, within(2.0));
        }

        @Test
        void lifecycleExpired_shouldCountTheTimeoutWithoutASample_whenTheStateLiesOutsideTheSteadyWindow() {
            final Harness harness = new Harness().lifecycleTimeout(Duration.ofMillis(500));
            harness.protocol.connectDelay(Duration.ofMinutes(1));
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO), Duration.ofMillis(100));

            harness.runToEnd();

            assertThat(bot.stoppedOnError()).isTrue();
            final StepStats actual = harness.latencies.stepStats().get(LoadBotState.LOGIN_CONNECT);
            assertThat(actual.timeouts()).isEqualTo(1);
            assertThat(actual.count()).isZero();
        }

        @Test
        void stateChanged_shouldRestartTheDeadline_whenTheLoadBotMovesOn() {
            final Harness harness = new Harness().lifecycleTimeout(Duration.ofSeconds(1));
            harness.protocol.connectDelay(Duration.ofMillis(900)).neverAcknowledge(IntentKind.LOGIN);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO), Duration.ofMillis(100));

            harness.runFor(Duration.ofMillis(1_500));

            assertThat(bot.state())
                    .as("900 ms in the first state, 600 ms in the second")
                    .isEqualTo(LoadBotState.LOGIN_AUTH);
            assertThat(bot.stoppedOnError()).isFalse();

            harness.runFor(Duration.ofMillis(500));

            assertThat(bot.stoppedOnError()).isTrue();
        }

        @Test
        void stateChanged_shouldHoldNoDeadline_whenTheLoadBotStaysAtItsFinalState() {
            final Harness harness = new Harness().lifecycleTimeout(Duration.ofSeconds(1));
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO).idle(), Duration.ofMillis(100));

            harness.runToEnd();

            assertThat(bot.reachedFinalState()).isTrue();
            assertThat(bot.stoppedOnError()).isFalse();
            assertThat(harness.latencies.stepStats()).isEmpty();
        }
    }

    @Nested
    class ArrivalFailures {
        @Test
        void expire_shouldCountAnArrivalTimeoutWithoutASample_whenItFallsOutsideTheSteadyWindow() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.LOGIN);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO), Duration.ofMillis(500));

            harness.runToEnd();

            final IntentStats actual = harness.latencies.stats().get(IntentKind.LOGIN);
            assertThat(actual.sent()).isEqualTo(1);
            assertThat(actual.timeouts()).isEqualTo(1);
            assertThat(actual.acknowledged()).isZero();
            assertThat(harness.latencies.histogram(IntentKind.LOGIN).getTotalCount())
                    .as("the steady window measures no arrival")
                    .isZero();
        }

        @Test
        void failed_shouldCountAPendingArrivalIntentAsAnError_whenItFallsOutsideTheSteadyWindow() {
            final Harness harness = new Harness();
            harness.protocol.failOnEnter(index -> true);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            assertThat(bot.stoppedOnError()).isTrue();
            assertThat(harness.latencies.sent(IntentKind.ENTER_WORLD)).isEqualTo(1);
            assertThat(harness.latencies.errors(IntentKind.ENTER_WORLD)).isEqualTo(1);
        }

        @Test
        void acknowledged_shouldCountNothing_whenAnArrivalSucceedsOutsideTheSteadyWindow() {
            final Harness harness = new Harness();
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            assertThat(harness.latencies.stats()).doesNotContainKeys(IntentKind.LOGIN, IntentKind.ENTER_WORLD);
        }
    }

    @Nested
    class Timeout {
        @Test
        void expire_shouldCountTimeouts_whenServerNeverAcknowledges() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO), Duration.ofMillis(500));

            harness.runToEnd();

            final IntentStats actual = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(actual.sent()).isEqualTo(STEADY_INTENTS);
            assertThat(actual.acknowledged()).isZero();
            assertThat(actual.timeouts()).isEqualTo(STEADY_INTENTS);
            assertThat(actual.p99Millis())
                    .as("a hanging tail enters the histogram at the timeout")
                    .isCloseTo(500.0, within(1.0));
            assertThat(harness.session().sent().getLast()).isEqualTo(new Logout());
            assertThat(bot.stoppedOnError()).isFalse();
        }

        @Test
        void acknowledged_shouldNotShortenLaterLatencies_whenAcknowledgementComesAfterTheTimeout() {
            final Harness harness = new Harness();
            harness.protocol.ackDelay(Duration.ofMillis(10)).slowAnswer(STEADY_ORDINAL, Duration.ofMillis(300));
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO), Duration.ofMillis(250));

            harness.runToEnd();

            final IntentStats actual = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(actual.timeouts()).isEqualTo(1);
            assertThat(actual.acknowledged()).isEqualTo(STEADY_INTENTS - 1);
            assertThat(actual.maxMillis())
                    .as("the slow intent at the timeout, above the next one waiting behind it")
                    .isCloseTo(250.0, within(1.0));
            assertThat(harness.latencies.histogram(IntentKind.MOVE_TO).getMinValue())
                    .as("no acknowledgement credited to a younger intent")
                    .isGreaterThanOrEqualTo(TimeUnit.MILLISECONDS.toNanos(10));
        }

        @Test
        void rejected_shouldTakeTheOldestIntentAndCountAnError() {
            final Harness harness = new Harness();
            harness.protocol.ackDelay(Duration.ofMillis(10)).reject(STEADY_ORDINAL);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            final IntentStats actual = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(harness.latencies.errors(IntentKind.MOVE_TO)).isEqualTo(1);
            assertThat(actual.timeouts()).isZero();
            assertThat(actual.acknowledged()).isEqualTo(STEADY_INTENTS - 1);
            assertThat(actual.maxMillis()).isBetween(9.0, 12.0);
        }

        @Test
        void expire_shouldPurgeExpiredIntents_whenTwoIntentTimeoutsPassed() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO), Duration.ofMillis(500));

            harness.runUntil(harness.timeline.measuredStart() + TimeUnit.SECONDS.toNanos(3));

            assertThat(bot.pendingCount()).as("only the last second of intents").isBetween(9, 11);
            assertThat(harness.latencies.timeouts(IntentKind.MOVE_TO)).isBetween(25L, 26L);
        }
    }

    @Nested
    class Failure {
        @Test
        void failed_shouldStopWithErrorAndCountPendingIntentsAsErrors() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runUntil(harness.timeline.measuredStart() + TimeUnit.SECONDS.toNanos(1));

            harness.session().fail();
            harness.runToEnd();

            assertThat(bot.stoppedOnError()).isTrue();
            assertThat(bot.state()).isEqualTo(LoadBotState.STOPPED);
            assertThat(harness.stops).isEqualTo(1);
            assertThat(harness.latencies.sent(IntentKind.MOVE_TO)).isEqualTo(10);
            assertThat(harness.latencies.errors(IntentKind.MOVE_TO)).isEqualTo(10);
            assertThat(harness.latencies.timeouts(IntentKind.MOVE_TO)).isZero();
        }

        @Test
        void stateChanged_shouldStopWithError_whenConnectionDropsBeforeLogout() {
            final Harness harness = new Harness();
            harness.protocol.dropOnEnter(index -> true);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            assertThat(bot.stoppedOnError()).isTrue();
            assertThat(harness.stops).isEqualTo(1);
        }

        @Test
        void send_shouldStopWithError_whenProtocolCannotExpressTheIntent() {
            final Harness harness = new Harness();
            harness.protocol.capabilities(LoadBot.lifecycleIntents(LoadBotState.IN_GAME));
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            assertThat(bot.stoppedOnError()).isTrue();
            assertThat(harness.session().sent()).noneMatch(MoveTo.class::isInstance);
        }
    }

    @Nested
    class Observations {
        @Test
        void observed_shouldKeepOwnStateAndVisibleObjects() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runFor(Duration.ofMillis(10));
            final Position there = Position.builder().x(1).y(2).z(3).build();
            final Position elsewhere = Position.builder().x(4).y(5).z(6).build();
            final ObjectSeen monster = ObjectSeen.builder()
                    .objectId(2_000)
                    .kind(ObjectSeen.Kind.NPC)
                    .position(there)
                    .build();

            harness.session().emit(monster);
            harness.session()
                    .emit(ObjectSeen.builder()
                            .objectId(2_001)
                            .kind(ObjectSeen.Kind.CHARACTER)
                            .position(there)
                            .loadBot(1)
                            .build());
            harness.session()
                    .emit(ObjectMoved.builder()
                            .objectId(2_000)
                            .position(elsewhere)
                            .build());
            harness.session().emit(new ObjectGone(2_001));
            harness.session()
                    .emit(ObjectMoved.builder()
                            .objectId(bot.selfObjectId())
                            .position(there)
                            .build());
            harness.session().emit(StatusChanged.builder().hp(50).mp(20).build());
            harness.runFor(Duration.ofMillis(1));

            assertThat(bot.selfObjectId()).isEqualTo(1_000);
            assertThat(bot.position()).isEqualTo(there);
            assertThat(bot.hp()).isEqualTo(50);
            assertThat(bot.mp()).isEqualTo(20);
            assertThat(bot.visibleObjects())
                    .containsExactly(monster.toBuilder().position(elsewhere).build());
        }
    }

    @Nested
    class Correlation {
        @Test
        void acknowledged_shouldConfirmTheIntentOfThatContent_whenAnAnswerArrivesOutOfOrder() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runUntil(harness.timeline.measuredStart() + TimeUnit.MILLISECONDS.toNanos(350));
            final MoveTo second = harness.sentMoves().get(harness.sentMoves().size() - 2);
            final int pending = bot.pendingCount();

            harness.listener.acknowledged(IntentKind.MOVE_TO, second.destination());

            assertThat(bot.pendingCount()).isEqualTo(pending - 1);
            assertThat(harness.latencies.histogram(IntentKind.MOVE_TO).getMaxValue())
                    .as("measured from the intent it answers, one action interval ago")
                    .isCloseTo(TimeUnit.MILLISECONDS.toNanos(150), within(TimeUnit.MILLISECONDS.toNanos(60)));
        }

        @Test
        void acknowledged_shouldNotCreditTheNextIntent_whenALateAnswerOutlivedItsIntent() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO), Duration.ofMillis(200));
            harness.runUntil(harness.timeline.measuredStart() + TimeUnit.MILLISECONDS.toNanos(50));
            final MoveTo late = harness.sentMoves().getLast();
            // Twice the timeout: the expired intent is purged, so nothing is left for this answer to land on.
            harness.runFor(Duration.ofMillis(600));
            final int pending = bot.pendingCount();

            harness.listener.acknowledged(IntentKind.MOVE_TO, late.destination());

            assertThat(bot.pendingCount()).isEqualTo(pending);
            assertThat(harness.latencies.histogram(IntentKind.MOVE_TO).getTotalCount())
                    .as("only the timeouts sit in the histogram, at the timeout")
                    .isEqualTo(harness.latencies.timeouts(IntentKind.MOVE_TO));
            assertThat(harness.latencies.histogram(IntentKind.MOVE_TO).getMinValue())
                    .isCloseTo(TimeUnit.MILLISECONDS.toNanos(200), within(TimeUnit.MILLISECONDS.toNanos(1)));
        }

        @Test
        void acknowledged_shouldDropARepeat_whenNoIntentWaitsForTheContent() {
            final Harness harness = new Harness();
            final ScriptedScenario scenario = new ScriptedScenario(new Attack(77));
            harness.protocol.neverAcknowledge(IntentKind.ATTACK);
            final LoadBot bot = harness.start(scenario);
            harness.runFor(Duration.ofMillis(150));

            harness.listener.acknowledged(IntentKind.ATTACK, 77);
            assertThat(bot.pendingCount()).isZero();
            harness.listener.acknowledged(IntentKind.ATTACK, 77);

            assertThat(bot.pendingCount()).as("the server repeats its hits").isZero();
            assertThat(bot.state()).isEqualTo(LoadBotState.IN_GAME);
        }

        @Test
        void acknowledged_shouldTakeTheOldest_whenTheAnswerHasNoContent() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runUntil(harness.timeline.measuredStart() + TimeUnit.MILLISECONDS.toNanos(150));
            final int pending = bot.pendingCount();

            harness.listener.acknowledged(IntentKind.MOVE_TO);

            assertThat(bot.pendingCount()).isEqualTo(pending - 1);
        }
    }

    @Nested
    class Cast {
        @Test
        void casting_shouldLastTheHitTime() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new ScriptedScenario(new Attack(77)), Duration.ofMillis(500));
            harness.runFor(Duration.ofMillis(150));

            harness.session().emit(new CastStarted(Duration.ofMillis(300)));
            harness.runFor(Duration.ofMillis(200));
            final boolean during = bot.casting();
            harness.runFor(Duration.ofMillis(200));

            assertThat(during).isTrue();
            assertThat(bot.casting()).isFalse();
        }
    }

    @Nested
    class Neighbours {
        @Test
        void placeReported_shouldAskWhetherTheNearestAreShown_byWhatTheLoadBotSees() {
            final Harness harness = new Harness();
            harness.knownNearest = new KnownNearest(101);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO).idle());
            harness.runFor(Duration.ofMillis(50));
            final Position place = Position.builder().build();
            IntStream.rangeClosed(1, 100).forEach(other -> harness.knownNearest.stand(other, place));

            harness.listener.placeReported(place);
            harness.runFor(Duration.ofSeconds(2));
            IntStream.rangeClosed(1, 100)
                    .forEach(other -> harness.session()
                            .emit(ObjectSeen.builder()
                                    .objectId(5_000 + other)
                                    .kind(ObjectSeen.Kind.CHARACTER)
                                    .position(place)
                                    .loadBot(other)
                                    .build()));
            harness.runFor(Duration.ofMillis(1));
            harness.listener.placeReported(place);

            final KnownNearestStats actual = harness.knownNearest.stats().get(100);
            assertThat(actual.asked()).isEqualTo(2);
            assertThat(actual.knownShare()).isEqualTo(0.5);
            assertThat(actual.maxSeconds()).isCloseTo(2, within(0.01));
        }
    }

    @Nested
    class GivingUp {
        @Test
        void moveTo_shouldEndThePendingAttack_withoutATimeout() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.ATTACK);
            final Position there = Position.builder().x(1).y(2).z(3).build();
            final LoadBot bot =
                    harness.start(new ScriptedScenario(new Attack(77), new MoveTo(there)), Duration.ofMillis(500));

            harness.runFor(Duration.ofSeconds(1));

            assertThat(bot.failedIntents(IntentKind.ATTACK)).isZero();
        }

        @Test
        void attack_shouldTakeThePlaceOfAnUnansweredWalk_withoutATimeout() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO);
            harness.start(walkThenAttack(), Duration.ofMillis(500));

            harness.runToEnd();

            final IntentStats walks = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(walks.sent()).isPositive();
            assertThat(walks.acknowledged()).isZero();
            assertThat(walks.timeouts()).isZero();
            assertThat(walks.givenUp()).as("but the report shows them").isEqualTo(walks.sent());
        }

        @Test
        void walk_shouldCountTheUnansweredAttackAsGivenUp() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.ATTACK);
            final Position there = Position.builder().x(1).y(2).z(3).build();
            final List<Intent> script = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                script.add(new Attack(77));
                script.add(new MoveTo(there));
            }
            harness.start(new ScriptedScenario(script.toArray(Intent[]::new)), Duration.ofMillis(500));

            harness.runToEnd();

            final IntentStats attacks = harness.latencies.stats().get(IntentKind.ATTACK);
            assertThat(attacks.givenUp()).isPositive().isEqualTo(attacks.sent());
            assertThat(attacks.timeouts()).isZero();
        }

        @Test
        void refusal_shouldCountAsRejected_notAsATimeout() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO).refuse(IntentKind.MOVE_TO);
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            final IntentStats walks = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(walks.sent()).isPositive();
            assertThat(walks.errors()).isEqualTo(walks.sent());
            assertThat(walks.timeouts()).isZero();
            assertThat(walks.maxMillis()).as("it was no wait").isZero();
            assertThat(bot.failedIntents(IntentKind.MOVE_TO)).isPositive();
        }

        @Test
        void refusal_shouldCountForNothing_whenTheServerBeginsTheWalkLater() {
            final Harness harness = new Harness();
            harness.protocol.ackDelay(Duration.ofMillis(300)).refuse(IntentKind.MOVE_TO);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));

            harness.runToEnd();

            final IntentStats walks = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(walks.acknowledged()).isPositive().isEqualTo(walks.sent());
            assertThat(walks.errors()).isZero();
            assertThat(walks.p50Millis()).isCloseTo(300.0, within(5.0));
        }

        @Test
        void refusal_shouldStayGivenUp_whenAnAttackTakesThePlaceOfTheWalk() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.MOVE_TO).refuse(IntentKind.MOVE_TO);
            harness.start(walkThenAttack(), Duration.ofMillis(500));

            harness.runToEnd();

            final IntentStats walks = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(walks.givenUp()).isPositive().isEqualTo(walks.sent());
            assertThat(walks.errors()).isZero();
        }

        /** Otherwise a slow server would look fast: its late answers would vanish from the latencies. */
        @Test
        void attack_shouldLeaveTheLateAnswerToAWalkInTheLatencies() {
            final Harness harness = new Harness();
            harness.protocol.ackDelay(Duration.ofMillis(300));
            harness.start(walkThenAttack(), Duration.ofMillis(500));

            harness.runToEnd();

            final IntentStats walks = harness.latencies.stats().get(IntentKind.MOVE_TO);
            assertThat(walks.acknowledged()).isPositive();
            assertThat(walks.p50Millis()).isCloseTo(300.0, within(5.0));
        }

        /** An attack 100 ms after each walk, then longer than the timeout nothing that takes its place. */
        private static ScriptedScenario walkThenAttack() {
            final Position there = Position.builder().x(1).y(2).z(3).build();
            final List<Intent> script = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                script.add(new MoveTo(there));
                script.add(new Attack(77));
                script.addAll(Collections.nCopies(8, new Say("pause")));
            }
            return new ScriptedScenario(script.toArray(Intent[]::new));
        }

        @Test
        void entered_shouldForgetWhatWasSeen_whenTheLoadBotComesBack() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new ScriptedScenario(), Duration.ofMillis(500));
            harness.runFor(Duration.ofMillis(150));
            harness.session()
                    .emit(ObjectSeen.builder()
                            .objectId(77)
                            .kind(ObjectSeen.Kind.MONSTER)
                            .position(Position.builder().build())
                            .build());

            harness.session()
                    .emit(Entered.builder()
                            .selfObjectId(1)
                            .position(Position.builder().build())
                            .build());

            assertThat(bot.visibleObjects()).isEmpty();
        }
    }

    @Nested
    class Death {
        @Test
        void died_shouldEndWhatTheLoadBotWasDoing_withoutATimeout() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.ATTACK);
            final LoadBot bot = harness.start(new ScriptedScenario(new Attack(77)), Duration.ofMillis(500));
            harness.runFor(Duration.ofMillis(150));

            harness.session().emit(new Died(bot.selfObjectId()));
            harness.runFor(Duration.ofSeconds(1));

            assertThat(bot.dead()).isTrue();
            assertThat(bot.failedIntents(IntentKind.ATTACK)).isZero();
        }

        @Test
        void revived_shouldBringTheLoadBotBack() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runFor(Duration.ofMillis(10));

            harness.session().emit(new Died(bot.selfObjectId()));
            harness.session().emit(new Revived(bot.selfObjectId()));
            harness.runFor(Duration.ofMillis(1));

            assertThat(bot.dead()).isFalse();
        }

        @Test
        void died_shouldEndTheAttackOnTheTarget_whenAnotherKilledIt() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.ATTACK);
            final LoadBot bot = harness.start(new ScriptedScenario(new Attack(77)), Duration.ofMillis(500));
            harness.runFor(Duration.ofMillis(150));

            harness.session().emit(new Died(77));
            harness.runFor(Duration.ofSeconds(1));

            assertThat(bot.failedIntents(IntentKind.ATTACK)).isZero();
        }

        @Test
        void died_shouldEndTheCastOnTheTarget_whenAnotherKilledIt() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.USE_SKILL);
            final LoadBot bot =
                    harness.start(new ScriptedScenario(new Attack(77), new UseSkill(190)), Duration.ofMillis(500));
            harness.runFor(Duration.ofMillis(250));

            harness.session().emit(new Died(77));
            harness.runFor(Duration.ofSeconds(1));

            assertThat(bot.failedIntents(IntentKind.USE_SKILL)).isZero();
        }

        @Test
        void objectSeen_shouldNotReviveAnObject_whenItIsSentAgain() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runFor(Duration.ofMillis(10));
            final ObjectSeen seen = ObjectSeen.builder()
                    .objectId(2_000)
                    .kind(ObjectSeen.Kind.MONSTER)
                    .position(FakeProtocol.SPAWN)
                    .build();

            harness.session().emit(seen);
            harness.session().emit(new Died(2_000));
            harness.session().emit(seen);
            harness.runFor(Duration.ofMillis(1));
            assertThat(bot.visibleObject(2_000).dead()).isTrue();

            harness.session().emit(new Revived(2_000));
            harness.runFor(Duration.ofMillis(1));
            assertThat(bot.visibleObject(2_000).dead()).isFalse();
        }
    }

    @Nested
    class Clan {
        @Test
        void invitation_shouldStandUntilItIsAccepted() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new ScriptedScenario(new AcceptInvitation(Union.CLAN)));
            harness.runFor(Duration.ofMillis(1));
            assertThat(bot.invitation()).isNull();

            harness.listener.observed(new Invited(Union.CLAN));
            assertThat(bot.invitation()).isEqualTo(Union.CLAN);
            harness.runFor(Duration.ofSeconds(2));

            assertThat(bot.invitation()).isNull();
        }

        @Test
        void party_shouldHoldItsMembersAsLastShown_untilItIsClosed() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new ScriptedScenario());
            harness.runFor(Duration.ofMillis(1));

            harness.listener.observed(member(7, 100));
            harness.listener.observed(member(8, 100));
            harness.listener.observed(member(7, 40));
            assertThat(bot.party()).containsExactlyInAnyOrder(member(7, 40), member(8, 100));
            harness.listener.observed(new PartyMemberLeft(8));
            assertThat(bot.party()).containsExactly(member(7, 40));
            harness.listener.observed(new PartyClosed());

            assertThat(bot.party()).isEmpty();
        }

        private static PartyMemberShown member(int objectId, int hp) {
            return PartyMemberShown.builder()
                    .objectId(objectId)
                    .hp(hp)
                    .maxHp(100)
                    .build();
        }

        @Test
        void inClan_shouldHold_onceTheServerShowsTheMembers() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new ScriptedScenario());
            harness.runFor(Duration.ofMillis(1));
            assertThat(bot.inClan()).isFalse();

            harness.listener.observed(new ClanShown());

            assertThat(bot.inClan()).isTrue();
        }
    }

    @Nested
    class Failures {
        @Test
        void lastFailedTarget_shouldBeTheOneTheSkillWasUsedOn_whenAnotherIsAttackedMeanwhile() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.USE_SKILL);
            final LoadBot bot = harness.start(
                    new ScriptedScenario(new Attack(77), new UseSkill(5), new Attack(78)), Duration.ofMillis(500));

            harness.runFor(Duration.ofSeconds(2));

            assertThat(bot.failedIntents(IntentKind.USE_SKILL)).isEqualTo(1);
            assertThat(bot.lastFailedTarget()).isEqualTo(77);
        }

        @Test
        void failedIntents_shouldCountTimeoutsAndRejections() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.ATTACK);
            final LoadBot bot = harness.start(new ScriptedScenario(new Attack(77)), Duration.ofMillis(200));
            harness.runFor(Duration.ofMillis(350));

            assertThat(bot.failedIntents(IntentKind.ATTACK)).isEqualTo(1);
            assertThat(bot.failedIntents(IntentKind.MOVE_TO)).isZero();
        }

        @Test
        void waiting_shouldEndWithTheTimeout() {
            final Harness harness = new Harness();
            harness.protocol.neverAcknowledge(IntentKind.ATTACK);
            final LoadBot bot = harness.start(new ScriptedScenario(new Attack(77)), Duration.ofMillis(200));
            harness.runFor(Duration.ofMillis(150));
            final boolean sent = bot.waiting(IntentKind.ATTACK);
            harness.runFor(Duration.ofMillis(200));

            assertThat(sent).isTrue();
            assertThat(bot.waiting(IntentKind.ATTACK)).isFalse();
        }
    }

    @Nested
    class Seeding {
        @Test
        void chooseCharacter_shouldCreateFirst_thenSelect_whenTheScenarioNamesACharacter() {
            final Harness harness = new Harness();
            final CreateCharacter character =
                    CreateCharacter.builder().name("load0").classId(10).build();
            harness.start(new ScriptedScenario().creating(character));

            harness.runFor(Duration.ofMillis(50));

            assertThat(harness.session().sent().subList(2, 5))
                    .containsExactly(character, new SelectCharacter(2), new EnterWorld());
        }

        @Test
        void act_shouldLogOutAheadOfTheRampDown_whenTheBehaviourSaysLogout() {
            final Harness harness = new Harness();
            final LoadBot bot = harness.start(new ScriptedScenario(new Logout()));

            harness.runUntil(harness.timeline.measuredStart());

            assertThat(harness.session().sent().getLast()).isEqualTo(new Logout());
            assertThat(bot.state()).isEqualTo(LoadBotState.STOPPED);
            assertThat(bot.stoppedOnError()).isFalse();
            assertThat(bot.logoutConfirmed()).isTrue();
        }
    }

    @Nested
    class Frames {
        @Test
        void frameHandled_shouldRecordTheMeasuredPhaseOnly() {
            final Harness harness = new Harness();
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runFor(Duration.ofMillis(10));

            harness.listener.frameHandled(1_000);
            harness.runUntil(harness.timeline.measuredStart());
            harness.listener.frameHandled(1_000);

            assertThat(harness.latencies.frameStats().frames()).isEqualTo(1);
        }
    }

    @Nested
    class ServerLists {
        @Test
        void serverListed_shouldRecord_whenTheArrivalIsMeasured() {
            final Harness harness = new Harness().ramp(RAMP);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO).measuredPhase(MeasuredPhase.RAMP));
            harness.runFor(Duration.ofMillis(10));

            harness.listener.serverListed(1_000, false);

            assertThat(harness.latencies.serverListStats().uncounted()).isEqualTo(1);
        }

        @Test
        void serverListed_shouldCountNoMissingCount_whenTheLoadBotHasNoCharacterYet() {
            final Harness harness = new Harness().ramp(RAMP);
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO)
                    .measuredPhase(MeasuredPhase.RAMP)
                    .creating(
                            CreateCharacter.builder().name("load0").classId(10).build()));
            harness.runFor(Duration.ofMillis(10));

            harness.listener.serverListed(1_000, false);

            assertThat(harness.latencies.serverListStats())
                    .extracting(ServerListStats::lists, ServerListStats::uncounted)
                    .containsExactly(1L, 0L);
        }

        @Test
        void serverListed_shouldRecordNothing_whenTheArrivalRunsBeforeTheMeasuredPhase() {
            final Harness harness = new Harness();
            harness.start(new FakeScenario(INTERVAL, Duration.ZERO));
            harness.runFor(Duration.ofMillis(10));

            harness.listener.serverListed(1_000, true);

            assertThat(harness.latencies.serverListStats()).isNull();
        }
    }

    @Nested
    class Determinism {
        @Test
        void act_shouldSendTheSameIntents_whenSeedAndIndexAreTheSame() {
            final List<Intent> first = sentIntents(42, 3);
            final List<Intent> second = sentIntents(42, 3);

            assertThat(second).isEqualTo(first);
            assertThat(sentIntents(42, 4)).isNotEqualTo(first);
            assertThat(sentIntents(43, 3)).isNotEqualTo(first);
        }

        private List<Intent> sentIntents(long seed, int index) {
            final Harness harness = new Harness();
            harness.start(new FakeScenario(INTERVAL, Duration.ofMillis(30)), seed, index, DEFAULT_TIMEOUT);
            harness.runToEnd();
            return harness.session().sent();
        }

        @ParameterizedTest(name = "seed {0}, index {1} vs {2}")
        @CsvSource({"0, 0, 1", "42, 1, 2", "-1, 7, 8", "42, 0, 1000"})
        void seedOf_shouldDiffer_whenIndexesDiffer(long seed, int index, int other) {
            assertThat(LoadBot.seedOf(seed, index)).isNotEqualTo(LoadBot.seedOf(seed, other));
        }
    }

    private static LoadBotState previous(LoadBotState state) {
        return LoadBotState.values()[state.ordinal() - 1];
    }

    private static final class ScriptedScenario implements LoadScenario {
        private final ArrayDeque<Intent> intents = new ArrayDeque<>();
        private CreateCharacter character;

        private ScriptedScenario(Intent... intents) {
            this.intents.addAll(List.of(intents));
        }

        private ScriptedScenario creating(CreateCharacter value) {
            character = value;
            return this;
        }

        @Override
        public String id() {
            return "load-scripted";
        }

        @Override
        public Set<IntentKind> requires() {
            return Set.of();
        }

        @Override
        public CreateCharacter characterToCreate(LoadBotIdentity identity) {
            return character;
        }

        @Override
        public LoadBehaviour behaviour(LoadBotView bot) {
            return new LoadBehaviour() {
                @Override
                public Optional<ActionSchedule> schedule() {
                    return Optional.of(ActionSchedule.builder()
                            .interval(INTERVAL)
                            .jitter(Duration.ZERO)
                            .build());
                }

                @Override
                public Intent next(LoadBotView view, RandomGenerator random) {
                    return intents.pollFirst();
                }
            };
        }
    }

    private static final class Harness {
        private final MockTicker ticker = Ticker.newMockTicker();
        private final EmbeddedChannel channel =
                EmbeddedChannel.builder().ticker(ticker).build();
        private final FakeProtocol protocol = new FakeProtocol(ticker::nanoTime);
        private final LatencyRecorder latencies = new LatencyRecorder();
        private Duration ramp = Duration.ZERO;
        private Duration lifecycleTimeout = DEFAULT_LIFECYCLE_TIMEOUT;
        private KnownNearest knownNearest;
        private RunTimeline timeline;
        private SessionListener listener;
        private int stops;

        Harness ramp(Duration value) {
            ramp = value;
            return this;
        }

        Harness lifecycleTimeout(Duration value) {
            lifecycleTimeout = value;
            return this;
        }

        LoadBot start(LoadScenario scenario) {
            return start(scenario, DEFAULT_TIMEOUT);
        }

        LoadBot start(LoadScenario scenario, Duration intentTimeout) {
            return start(scenario, 42, 0, intentTimeout);
        }

        LoadBot start(LoadScenario scenario, long seed, int index, Duration intentTimeout) {
            final InjectionProfile profile = InjectionProfile.builder()
                    .bots(index + 1)
                    .ramp(ramp)
                    .warmUp(WARM_UP)
                    .steady(STEADY)
                    .rampDown(Duration.ZERO)
                    .build();
            timeline = new RunTimeline(profile, scenario.measuredPhase(), ticker::nanoTime);
            final LoadBotIdentity identity = LoadBotIdentity.builder()
                    .index(index)
                    .account("load" + index)
                    .password("secret")
                    .characterSlot(2)
                    .build();
            final LoadBot bot = new LoadBot(
                    identity,
                    seed,
                    channel.eventLoop(),
                    new ListenerCapture(),
                    scenario,
                    timeline,
                    latencies,
                    intentTimeout,
                    lifecycleTimeout,
                    knownNearest,
                    () -> stops++);
            bot.start();
            return bot;
        }

        FakeProtocol.Session session() {
            return protocol.sessions().getFirst();
        }

        List<MoveTo> sentMoves() {
            return session().sent().stream()
                    .filter(MoveTo.class::isInstance)
                    .map(MoveTo.class::cast)
                    .toList();
        }

        void runFor(Duration duration) {
            runUntil(ticker.nanoTime() + duration.toNanos());
        }

        void runUntil(long time) {
            channel.runPendingTasks();
            while (ticker.nanoTime() - time < 0) {
                ticker.advance(1, TimeUnit.MILLISECONDS);
                channel.runPendingTasks();
            }
        }

        void runToEnd() {
            runUntil(timeline.end() + TimeUnit.SECONDS.toNanos(6));
        }

        /** The fake protocol, keeping the listener so a test can report lifecycle steps the fake never sends. */
        private final class ListenerCapture implements ClientProtocol {
            @Override
            public String id() {
                return protocol.id();
            }

            @Override
            public Set<IntentKind> capabilities() {
                return protocol.capabilities();
            }

            @Override
            public LoadBotState lastState() {
                return protocol.lastState();
            }

            @Override
            public boolean hasServer() {
                return protocol.hasServer();
            }

            @Override
            public IoHandlerFactory ioHandlerFactory() {
                return protocol.ioHandlerFactory();
            }

            @Override
            public ClientSession open(LoadBotIdentity identity, EventLoop loop, SessionListener sessionListener) {
                listener = sessionListener;
                return protocol.open(identity, loop, sessionListener);
            }
        }
    }
}
