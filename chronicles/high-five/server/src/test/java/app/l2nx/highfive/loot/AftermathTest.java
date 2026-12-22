/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AftermathTest {
    private static final Duration NEXT_PASS = Duration.ofMillis(1);

    private final List<Integer> done = new ArrayList<>();
    private long nanos;
    private final Aftermath queue = new Aftermath(() -> nanos);
    private Aftermath previous;

    @BeforeEach
    void bind() {
        previous = WorldLoopExtension.callInPass(() -> Aftermath.swap(queue));
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> Aftermath.swap(previous));
    }

    private void change(int number, Duration takes) {
        Aftermath.add(() -> {
            nanos += takes.toNanos();
            done.add(number);
        });
    }

    private void changes(int from, int to, Duration each) {
        for (int number = from; number <= to; number++) {
            change(number, each);
        }
    }

    @Nested
    class Add {
        @Test
        void add_shouldHappenAtOnce_whileThePassHasTime() {
            WorldLoopExtension.runInPass(() -> {
                changes(1, 3, Duration.ofMillis(1));

                assertThat(done).containsExactly(1, 2, 3);
            });
        }

        @Test
        void add_shouldDoFiveMillisecondsOfWorkInAPass_inTheOrderItCame() {
            WorldLoopExtension.runInPass(() -> changes(1, 12, Duration.ofMillis(1)));
            assertThat(done).containsExactly(1, 2, 3, 4, 5);

            WorldLoopExtension.passAfter(NEXT_PASS);
            assertThat(done).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);

            WorldLoopExtension.passAfter(NEXT_PASS);
            assertThat(done).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        }

        @Test
        void add_shouldGoBehindWhatWaits_whenANewPassHasTime() {
            WorldLoopExtension.runInPass(() -> changes(1, 6, Duration.ofMillis(5)));

            WorldLoopExtension.passAfter(NEXT_PASS);
            WorldLoopExtension.runInPass(() -> change(7, Duration.ZERO));
            for (int pass = 0; pass < 5; pass++) {
                WorldLoopExtension.passAfter(NEXT_PASS);
            }

            assertThat(done).containsExactly(1, 2, 3, 4, 5, 6, 7);
        }

        @Test
        void add_shouldGoOnWithTheNext_whenOneFails() {
            WorldLoopExtension.runInPass(() -> {
                change(1, Aftermath.PASS_SHARE);
                Aftermath.add(() -> {
                    throw new IllegalStateException("a broken drop");
                });
                change(2, Duration.ZERO);
            });

            WorldLoopExtension.passAfter(NEXT_PASS);

            assertThat(done).containsExactly(1, 2);
        }
    }

    @Nested
    class Leaving {
        @Test
        void leaving_shouldGiveThePlayerWhatIsDue_andLeaveTheRestWaiting() {
            final Player leaver = mock(Player.class);
            final Player other = mock(Player.class);
            WorldLoopExtension.runInPass(() -> {
                change(1, Aftermath.PASS_SHARE);
                Aftermath.add(leaver, () -> done.add(2));
                Aftermath.add(other, () -> done.add(3));
                Aftermath.add(leaver, () -> done.add(4));

                queue.leaving(leaver);

                assertThat(done).containsExactly(1, 2, 4);
            });

            WorldLoopExtension.passAfter(NEXT_PASS);
            assertThat(done).containsExactly(1, 2, 4, 3);
        }
    }

    @Nested
    class Settle {
        @Test
        void settle_shouldLeaveWhatIsDueToNobodyInParticular_whenThereIsNoPlayer() {
            WorldLoopExtension.runInPass(() -> {
                changes(1, 2, Aftermath.PASS_SHARE);

                Aftermath.settle(null);

                assertThat(done).containsExactly(1);
            });
        }
    }

    @Nested
    class Finish {
        @Test
        void finish_shouldDoAllThatWaits() {
            WorldLoopExtension.runInPass(() -> {
                changes(1, 4, Aftermath.PASS_SHARE);

                queue.finish();

                assertThat(done).containsExactly(1, 2, 3, 4);
            });
        }
    }
}
