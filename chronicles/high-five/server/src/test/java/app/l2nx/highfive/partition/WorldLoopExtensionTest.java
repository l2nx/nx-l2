/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldLoopExtensionTest {
    @Nested
    @ExtendWith(WorldLoopExtension.class)
    class RunInPass {
        @Test
        void runInPass_shouldRunTheBodyOnTheBoundWorldLoop(Loop world) {
            final List<Boolean> ranInLoop = new ArrayList<>();

            WorldLoopExtension.runInPass(
                    () -> ranInLoop.add(WorldPartition.loop().inLoop()));

            assertThat(WorldPartition.loop()).isSameAs(world);
            assertThat(ranInLoop).containsExactly(true);
        }

        @Test
        void runInPass_shouldThrowTheFirstErrorOnce_whenSomeAreHandedIn() {
            final IllegalStateException first = new IllegalStateException("first");

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        WorldLoopExtension.fail(first);
                        WorldLoopExtension.fail(new IllegalStateException("second"));
                    }))
                    .isSameAs(first);

            WorldLoopExtension.runInPass(() -> {});
        }

        @Test
        void runInPass_shouldThrowTheErrorOfAnEarlierPass_whenTheTestRanItItself(Loop world) {
            final IllegalStateException error = new IllegalStateException("own pass");
            world.execute(() -> WorldLoopExtension.fail(error));
            world.runPass(world.getPassTime());

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {})).isSameAs(error);
        }
    }

    @Nested
    @ExtendWith(WorldLoopExtension.class)
    class PassAfter {
        @Test
        void passAfter_shouldFireTimers_whenTheirDelayHasPassed() {
            final List<String> ran = new ArrayList<>();
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.loop().schedule(() -> ran.add("timer"), 100, TimeUnit.MILLISECONDS));

            WorldLoopExtension.passAfter(Duration.ofMillis(99));
            assertThat(ran).isEmpty();

            WorldLoopExtension.passAfter(Duration.ofMillis(1));
            assertThat(ran).containsExactly("timer");
        }

        @Test
        void passAfter_shouldFireEveryDueTimer_whenOneIsSlowInRealTime() {
            final List<String> ran = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loop()
                        .schedule(
                                () -> {
                                    spendMoreThanTheDeadlineBudget();
                                    ran.add("slow");
                                },
                                100,
                                TimeUnit.MILLISECONDS);
                WorldPartition.loop().schedule(() -> ran.add("next"), 100, TimeUnit.MILLISECONDS);
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(100));

            assertThat(ran).containsExactly("slow", "next");
        }

        @Test
        void passAfter_shouldThrowOnce_whenAnErrorIsHandedIn() {
            final IllegalStateException error = new IllegalStateException("timer");
            WorldLoopExtension.runInPass(() ->
                    WorldPartition.loop().schedule(() -> WorldLoopExtension.fail(error), 100, TimeUnit.MILLISECONDS));

            assertThatThrownBy(() -> WorldLoopExtension.passAfter(Duration.ofMillis(100)))
                    .isSameAs(error);

            WorldLoopExtension.passAfter(Duration.ofMillis(100));
        }

        private static void spendMoreThanTheDeadlineBudget() {
            final long end = System.nanoTime()
                    + EngineProperties.defaults().deadlineBudget().plusMillis(5).toNanos();
            while (System.nanoTime() < end) {
                Thread.onSpinWait();
            }
        }
    }

    @Nested
    class PerTest {
        @RegisterExtension
        static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

        @RepeatedTest(2)
        void perTest_shouldBindAFreshLoop_forEveryTest(Loop world) {
            WorldLoopExtension.runInPass(() -> world.addSystem("probe", Duration.ofMillis(1), (loop, now) -> {}));

            assertThat(WorldPartition.loop()).isSameAs(world);
        }

        /** The ids begin anew with each test, so the object of an earlier one was found instead of its own. */
        @RepeatedTest(2)
        void perTest_shouldBeginWithAnEmptyWorld() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(World.getVisibleObjects()).isEmpty();
                World.addObject(mock(WorldObject.class));
            });
        }
    }
}
