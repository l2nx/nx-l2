/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MassWorkTest {
    private static final Duration PIECE = MassWork.SHARE.dividedBy(2);
    private static final Duration SMALL_PIECE = MassWork.SHARE.dividedBy(10);

    private final List<Integer> done = new ArrayList<>();
    private final List<Optional<String>> caughtUp = new ArrayList<>();
    private long nanos;
    private final MassWork work = new MassWork(() -> nanos);
    private MassWork previous;

    @BeforeEach
    void setUp() {
        previous = MassWork.swap(work);
    }

    @AfterEach
    void tearDown() {
        // What still waits would have its turn in the next test.
        WorldLoopExtension.runInPass(() -> MassWork.finish());
        // A pass whose timers were late makes the loop of the next test begin behind.
        WorldLoopExtension.passAfter(Duration.ZERO);
        MassWork.swap(previous);
    }

    private void piece(int number) {
        nanos += PIECE.toNanos();
        done.add(number);
    }

    private void runInOnePass(int pieces) {
        WorldLoopExtension.runInPass(() -> ask(Kind.CROWD, pieces));
    }

    private void ask(Kind kind, int pieces) {
        IntStream.range(0, pieces).forEach(number -> MassWork.run(kind, () -> piece(number)));
    }

    @Test
    void run_shouldWorkAtOnce_whileTheShareLasts() {
        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.CROWD, () -> piece(0));
            assertThat(done).containsExactly(0);
        });
    }

    @Test
    void waiting_shouldCountThePiecesOfTheKindThatHaveNoTurnYet() {
        runInOnePass(5);

        assertThat(work.waiting(Kind.CROWD)).isEqualTo(3);
        assertThat(work.waiting(Kind.LOOT)).isZero();
    }

    @Test
    void run_shouldLeaveTheRestToLaterIntervals_inOrder() {
        runInOnePass(5);
        assertThat(done).containsExactly(0, 1);

        WorldLoopExtension.passAfter(MassWork.INTERVAL.minusMillis(1));
        assertThat(done).hasSize(2);

        WorldLoopExtension.passAfter(Duration.ofMillis(1));
        assertThat(done).containsExactly(0, 1, 2, 3);

        WorldLoopExtension.passAfter(MassWork.INTERVAL);
        assertThat(done).containsExactly(0, 1, 2, 3, 4);
    }

    @Test
    void run_shouldTakeLongerPauses_whileTimersAreLate() {
        WorldLoopExtension.runInPass(() -> {
            ReflectionTestUtils.setField(WorldPartition.loop(), "behind", true);
            IntStream.range(0, 4).forEach(number -> MassWork.run(Kind.CROWD, () -> piece(number)));
        });

        WorldLoopExtension.passAfter(MassWork.BUSY_INTERVAL.minusMillis(1));
        assertThat(done).hasSize(2);

        WorldLoopExtension.passAfter(Duration.ofMillis(1));
        assertThat(done).hasSize(4);
    }

    @Test
    void run_shouldPutWhatAPieceAsksForBehindTheOthers() {
        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.CROWD, () -> {
                piece(0);
                MassWork.run(Kind.CROWD, () -> piece(3));
            });
            MassWork.run(Kind.CROWD, () -> piece(1));
            MassWork.run(Kind.CROWD, () -> piece(2));
        });
        WorldLoopExtension.passAfter(MassWork.INTERVAL);

        assertThat(done).containsExactly(0, 3, 1, 2);
    }

    /** A summon does not wait until a thousand others have arrived. */
    @Test
    void runNext_shouldPutWhatAPieceAsksForBeforeTheOthers() {
        WorldLoopExtension.runInPass(() -> {
            IntStream.range(0, 3).forEach(number -> MassWork.run(Kind.PLAYER, () -> piece(number)));
            MassWork.run(Kind.PLAYER, () -> {
                piece(3);
                MassWork.runNext(Kind.PLAYER, null, () -> piece(4));
            });
            MassWork.run(Kind.PLAYER, () -> piece(5));
        });
        for (int i = 0; i < 6; i++) {
            WorldLoopExtension.passAfter(MassWork.INTERVAL);
        }

        assertThat(done).containsExactly(0, 1, 2, 3, 4, 5);
    }

    /** Or five hundred would all begin to leave, and the first of them be gone last. */
    @Test
    void goOnLeaving_shouldEndOneExitBeforeTheNext_whateverKindItIsOf() {
        WorldLoopExtension.runInPass(() -> {
            ask(Kind.CROWD, 2);
            for (int number : List.of(10, 20)) {
                MassWork.run(Kind.PLAYER, () -> {
                    piece(number);
                    MassWork.goOnLeaving(() -> piece(number + 1));
                });
            }
        });
        for (int i = 0; i < 4; i++) {
            WorldLoopExtension.passAfter(MassWork.INTERVAL);
        }

        assertThat(done).containsExactly(0, 1, 10, 11, 20, 21);
    }

    @Test
    void leaveLists_shouldBeOfWhoLooksAtAScreen_whenThePlayerHasLeftAtItsOwnWord() {
        final ClientView view = new ClientView(mock(Player.class), 0);
        ReflectionTestUtils.setField(view, "toLeave", new ArrayList<>());

        WorldLoopExtension.runInPass(() -> {
            ask(Kind.CROWD, 2);
            MassWork.leaveLists(view);
        });

        assertThat(work.waiting(Kind.PLAYER)).isOne();
        assertThat(work.waiting(Kind.LEAVING)).isZero();
    }

    @Test
    void run_shouldGoOn_whenAPieceFails() {
        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.CROWD, () -> piece(0));
            MassWork.run(Kind.CROWD, () -> piece(1));
            MassWork.run(Kind.CROWD, () -> {
                throw new IllegalStateException("broken");
            });
            MassWork.run(Kind.CROWD, () -> piece(2));
        });
        WorldLoopExtension.passAfter(MassWork.INTERVAL);

        assertThat(done).containsExactly(0, 1, 2);
    }

    @Test
    void run_shouldLetTheKindsTakeTurns() {
        WorldLoopExtension.runInPass(() -> {
            IntStream.range(0, 6).forEach(number -> MassWork.run(Kind.CROWD, () -> piece(number)));
            MassWork.run(Kind.PLAYER, () -> piece(10));
        });
        WorldLoopExtension.passAfter(MassWork.INTERVAL);

        assertThat(done).hasSize(4).startsWith(0, 1).contains(2, 10);
    }

    @Test
    void run_shouldDoWhatDecidesAFightFirst_whateverWaitsLonger() {
        WorldLoopExtension.runInPass(() -> {
            IntStream.range(0, 4).forEach(number -> MassWork.run(Kind.PLAYER, () -> piece(number)));
            IntStream.range(10, 13).forEach(number -> MassWork.run(Kind.HIT, () -> piece(number)));
        });
        assertThat(done).containsExactly(0, 1);

        WorldLoopExtension.passAfter(MassWork.INTERVAL);
        assertThat(done).containsExactly(0, 1, 10, 2);

        WorldLoopExtension.passAfter(MassWork.INTERVAL);
        assertThat(done).containsExactly(0, 1, 10, 2, 11, 12);
    }

    @Test
    void begin_shouldNotWait_whenThereIsNoTimeLeft() {
        WorldLoopExtension.runInPass(() -> {
            ask(Kind.CROWD, 3);
            MassWork.begin(Kind.CROWD, () -> piece(10));

            assertThat(done).containsExactly(0, 1, 10);
        });
    }

    @Test
    void begin_shouldTakeItsTimeFromThePiecesItAsksFor() {
        WorldLoopExtension.runInPass(() -> MassWork.begin(Kind.HIT, () -> {
            nanos += MassWork.SHARE.toNanos();
            ask(Kind.HIT, 3);
        }));
        assertThat(done).isEmpty();

        WorldLoopExtension.passAfter(MassWork.INTERVAL);
        assertThat(done).containsExactly(0, 1);
    }

    /** The caller may be in the middle of what a piece that waits would end. */
    @Test
    void begin_shouldLeaveToItsTurn_whatWaitedBefore() {
        final List<Integer> withinTheCaller = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> {
            // In the pass in which the next interval begins, before those that wait.
            WorldPartition.loop()
                    .schedule(
                            () -> {
                                MassWork.begin(Kind.CROWD, () -> ask(Kind.CROWD, 1));
                                withinTheCaller.addAll(done);
                            },
                            MassWork.INTERVAL.toMillis(),
                            TimeUnit.MILLISECONDS);
            ask(Kind.CROWD, 2);
            MassWork.run(Kind.CROWD, () -> piece(10));
        });
        WorldLoopExtension.passAfter(MassWork.INTERVAL);

        assertThat(withinTheCaller).containsExactly(0, 1);
        assertThat(done).containsExactly(0, 1, 10, 0);
    }

    /** Blows that take the whole share as soon as an interval begins, for longer than anybody should wait. */
    @ParameterizedTest(name = "as work that cannot wait: {0}")
    @ValueSource(booleans = {true, false})
    void whoComesAndWhoLeaves_shouldMoveOn_whileEachPassBeginsWithABlow(boolean cannotWait) {
        final Runnable strike = () -> nanos += MassWork.SHARE.toNanos();
        final Runnable blow =
                cannotWait ? () -> MassWork.begin(Kind.HIT, strike) : () -> MassWork.run(Kind.HIT, strike);
        final ScheduledFuture<?> blows = WorldLoopExtension.callInPass(() -> {
            ask(Kind.CROWD, 2);
            final ScheduledFuture<?> eachInterval = WorldPartition.loop()
                    .scheduleAtFixedRate(blow, 0, MassWork.INTERVAL.toMillis(), TimeUnit.MILLISECONDS);
            ask(Kind.PLAYER, 80);
            ask(Kind.LEAVING, 80);
            return eachInterval;
        });

        try (RecordedLogs logs = RecordedLogs.of(MassWork.class)) {
            // They need 80 of these shares, and three quarters of the time are the blows'.
            for (int interval = 0; interval < 400; interval++) {
                WorldLoopExtension.passAfter(MassWork.INTERVAL);
            }

            assertThat(done).hasSize(162);
            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .anyMatch(line -> line.startsWith("Mass work LEAVING has waited"));
        } finally {
            WorldLoopExtension.runInPass(() -> blows.cancel(false));
        }
    }

    /** A crowd has been struck already when the next blows come. */
    @Test
    void hitsThatWait_shouldLand_whileEachPassBeginsWithABlowAndManyLeave() {
        final List<Integer> hits = new ArrayList<>();
        final List<Integer> gone = new ArrayList<>();
        final ScheduledFuture<?> blows = WorldLoopExtension.callInPass(() -> {
            ask(Kind.CROWD, 2);
            final ScheduledFuture<?> eachInterval = WorldPartition.loop()
                    .scheduleAtFixedRate(
                            () -> MassWork.begin(Kind.HIT, () -> nanos += MassWork.SHARE.toNanos()),
                            0,
                            MassWork.INTERVAL.toMillis(),
                            TimeUnit.MILLISECONDS);
            IntStream.range(0, 20)
                    .forEach(number -> MassWork.run(Kind.HIT, () -> {
                        nanos += SMALL_PIECE.toNanos();
                        hits.add(number);
                    }));
            IntStream.range(0, 400)
                    .forEach(number -> MassWork.run(Kind.LEAVING, () -> {
                        nanos += SMALL_PIECE.toNanos();
                        gone.add(number);
                    }));
            return eachInterval;
        });

        try {
            for (int interval = 0; interval < 20; interval++) {
                WorldLoopExtension.passAfter(MassWork.INTERVAL);
            }

            assertThat(hits).hasSize(20);
            assertThat(gone).isNotEmpty();
        } finally {
            WorldLoopExtension.runInPass(() -> blows.cancel(false));
        }
    }

    @Test
    void begin_shouldFailBeforeItsCaller_andHoldNobody() {
        WorldLoopExtension.runInPass(() -> {
            assertThatThrownBy(() -> MassWork.begin(Kind.HIT, () -> {
                        throw new IllegalStateException("broken");
                    }))
                    .hasMessage("broken");
            ask(Kind.HIT, 1);
        });

        assertThat(done).containsExactly(0);
    }

    @Test
    void begin_shouldDoThePiecesItAsksForAtOnce_whileThereIsTime() {
        WorldLoopExtension.runInPass(() -> {
            MassWork.begin(Kind.HIT, () -> {
                ask(Kind.HIT, 2);
                done.add(-1);
            });

            assertThat(done).containsExactly(-1, 0, 1);
        });
    }

    @Test
    void kinds_shouldEachStandInOneOfTheTwoLists() {
        assertThat(Kind.values())
                .allSatisfy(
                        kind -> assertThat(MassWork.FIGHT.contains(kind)).isNotEqualTo(MassWork.OTHERS.contains(kind)));
    }

    /** Or a fight that lasts would keep everybody from leaving. Who looks at a screen has three turns, who is gone one. */
    @Test
    void run_shouldKeepAQuarterForTheOthers_inTurns_whileAFightLasts() {
        WorldLoopExtension.runInPass(() -> {
            IntStream.range(0, 20).forEach(number -> MassWork.run(Kind.HIT, () -> piece(number)));
            IntStream.range(100, 104).forEach(number -> MassWork.run(Kind.PLAYER, () -> piece(number)));
            IntStream.range(200, 204).forEach(number -> MassWork.run(Kind.LEAVING, () -> piece(number)));
        });
        for (int interval = 1; interval < 8; interval++) {
            WorldLoopExtension.passAfter(MassWork.INTERVAL);
        }

        assertThat(done).hasSize(16);
        assertThat(done.stream().filter(number -> number >= 100)).containsExactly(100, 101, 102, 200);
        assertThat(done.stream().filter(number -> number < 100))
                .containsExactlyElementsOf(IntStream.range(0, 12).boxed().toList());
    }

    /** Only what is spent while both wait decides whose turn it is. */
    @ParameterizedTest
    @CsvSource({"PLAYER, HIT", "HIT, PLAYER"})
    void run_shouldNotHoldAgainstAList_whatItDidWhileNothingWaited(Kind quiet, Kind other) {
        for (int interval = 0; interval < 40; interval++) {
            WorldLoopExtension.runInPass(() -> MassWork.run(quiet, () -> piece(0)));
            WorldLoopExtension.passAfter(MassWork.INTERVAL);
        }
        done.clear();

        WorldLoopExtension.runInPass(() -> {
            IntStream.range(0, 40).forEach(_ -> MassWork.run(other, () -> piece(1)));
            IntStream.range(0, 40).forEach(_ -> MassWork.run(quiet, () -> piece(2)));
        });
        for (int interval = 0; interval < 6; interval++) {
            WorldLoopExtension.passAfter(MassWork.INTERVAL);
        }

        // The first two run at once, before anything waits.
        assertThat(done.subList(2, done.size())).contains(1, 2);
    }

    /** Or players who come one by one would each take the time from the blows that wait. */
    @Test
    void run_shouldLetWhatDecidesAFightGoFirst_whenAnotherComesWhileItWaits() {
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.loop()
                    .schedule(
                            () -> MassWork.run(Kind.PLAYER, () -> piece(100)),
                            MassWork.INTERVAL.toMillis(),
                            TimeUnit.MILLISECONDS);
            ask(Kind.HIT, 6);
        });
        WorldLoopExtension.passAfter(MassWork.INTERVAL);

        assertThat(done).containsExactly(0, 1, 2, 100);
    }

    @Test
    void finish_shouldGiveThePlayerWhatIsDue_andLeaveTheOthersTheirPlace() {
        final Player leaving = mock(Player.class);
        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.CROWD, () -> piece(0));
            MassWork.run(Kind.CROWD, () -> piece(1));
            MassWork.run(Kind.CROWD, () -> piece(2));
            MassWork.run(Kind.CROWD, leaving, () -> piece(3));
            MassWork.run(Kind.CROWD, mock(Player.class), () -> piece(4));
            MassWork.run(Kind.CROWD, leaving, () -> piece(5));

            MassWork.finish(leaving);
            assertThat(done).containsExactly(0, 1, 3, 5);
            assertThat(work.waiting(Kind.CROWD)).isEqualTo(2);
            MassWork.finish(leaving);
        });
        WorldLoopExtension.passAfter(MassWork.INTERVAL);

        assertThat(done).containsExactly(0, 1, 3, 5, 2, 4);
        assertThat(work.waiting(Kind.CROWD)).isZero();
    }

    /** A hit that kills: the death asks for the experience of an earlier kill, which has to come before its penalty. */
    @Test
    void finish_shouldGiveTheRestOnce_whenAPieceAsksForItAgain() {
        final Player dying = mock(Player.class);
        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.CROWD, () -> piece(0));
            MassWork.run(Kind.CROWD, () -> piece(1));
            MassWork.run(Kind.HIT, dying, () -> {
                MassWork.finish(dying);
                piece(2);
            });
            MassWork.run(Kind.LOOT, dying, () -> piece(3));

            MassWork.finish(dying);
        });
        WorldLoopExtension.passAfter(MassWork.INTERVAL);

        assertThat(done).containsExactly(0, 1, 3, 2);
    }

    @Test
    void finish_shouldKeepNothingOfThePlayer_whenNobodyElseWaits() {
        final Player leaving = mock(Player.class);
        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.CROWD, () -> piece(0));
            MassWork.run(Kind.CROWD, () -> piece(1));
            MassWork.run(Kind.HIT, leaving, () -> piece(2));

            MassWork.finish(leaving);
        });

        assertThat(done).containsExactly(0, 1, 2);
        assertThat(work.held()).isZero();
    }

    @Test
    void finish_shouldDoAllOfIt_andWhateverComesLater_whenTheServerStops() {
        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.CROWD, () -> piece(0));
            MassWork.run(Kind.CROWD, () -> piece(1));
            MassWork.run(Kind.CROWD, () -> {
                piece(2);
                MassWork.run(Kind.CROWD, () -> piece(3));
            });

            MassWork.finish();
            MassWork.run(Kind.CROWD, () -> piece(4));
            assertThat(done).containsExactly(0, 1, 2, 3, 4);
        });
    }

    @Test
    void finish_shouldLeaveNothing_whenItComesFromWithinAPiece() {
        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.CROWD, () -> {
                piece(0);
                MassWork.run(Kind.CROWD, () -> piece(1));
                MassWork.run(Kind.LOOT, () -> piece(2));
                MassWork.finish();
            });
            assertThat(done).containsExactlyInAnyOrder(0, 1, 2);
        });
    }

    /** Mass work that asks for its next portion, as the end of an event does. */
    @Test
    void finish_shouldDoAChainOfAnyLength_withoutGoingDeeperEachTime() {
        final int[] left = {100_000};
        WorldLoopExtension.runInPass(() -> {
            MassWork.finish();
            next(left);
            assertThat(left[0]).isZero();
        });
    }

    private static void next(int[] left) {
        MassWork.run(Kind.CROWD, () -> {
            left[0]--;
            if (left[0] > 0) {
                next(left);
            }
        });
    }

    /** With assertions switched on, as under load. */
    @Test
    void run_shouldNotStop_whenAPieceBreaksThePass() {
        assertThatThrownBy(() -> {
                    WorldLoopExtension.runInPass(() -> {
                        MassWork.run(Kind.CROWD, () -> piece(0));
                        MassWork.run(Kind.CROWD, () -> piece(1));
                        MassWork.run(Kind.CROWD, () -> {
                            throw new AssertionError("broken");
                        });
                        MassWork.run(Kind.CROWD, () -> piece(2));
                    });
                    WorldLoopExtension.passAfter(MassWork.INTERVAL);
                })
                .isInstanceOf(AssertionError.class);

        WorldLoopExtension.passAfter(MassWork.INTERVAL);

        assertThat(done).containsExactly(0, 1, 2);
    }

    @Test
    void run_shouldWarnOfALongWait() {
        try (RecordedLogs logs = RecordedLogs.of(MassWork.class)) {
            runInOnePass(3);
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("Mass work CROWD has waited for 2000 ms, 0 more wait");
        }
    }

    /** Otherwise it would be in the log of every start, and nobody would read it any more. */
    @Test
    void run_shouldNotWarnOfWhatHasWaitedWhileTheWorldCaughtUp() {
        try (RecordedLogs logs = RecordedLogs.of(MassWork.class)) {
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.loop().whenCaughtUp(Duration.ofMinutes(1), caughtUp::add));
            runInOnePass(7);
            while (caughtUp.isEmpty()) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            }
            WorldLoopExtension.passAfter(MassWork.INTERVAL);
            WorldLoopExtension.passAfter(MassWork.INTERVAL);

            assertThat(done).hasSize(7);
            assertThat(logs.events()).isEmpty();
        }
    }
}
