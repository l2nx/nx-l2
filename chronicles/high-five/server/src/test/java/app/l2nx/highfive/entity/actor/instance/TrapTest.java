/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static app.l2nx.highfive.entity.actor.instance.TestNpcs.call;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.tasks.npc.trap.TrapUnsummonTask;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class TrapTest {
    private static final int LIFE_TIME = 5_000;

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(TestNpcs.OffLoopCall call) {
            final Runnable offLoop = call.prepare();

            assertThatThrownBy(offLoop::run)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<TestNpcs.OffLoopCall>> ownerCheckedCalls() {
            return Stream.of(
                    call("setHasLifeTime (accessor)", TrapTest::trap, trap -> trap.setHasLifeTime(false)),
                    call("isTriggered (accessor)", TrapTest::trap, Trap::isTriggered),
                    call("getOwner (accessor)", TrapTest::trap, Trap::getOwner),
                    call("getRemainingTime (accessor)", TrapTest::trap, Trap::getRemainingTime),
                    call("setRemainingTime (accessor)", TrapTest::trap, trap -> trap.setRemainingTime(1)),
                    call("hasLifeTime", TrapTest::trap, Trap::hasLifeTime),
                    call("updateAbnormalEffect (empty body)", TrapTest::trap, Trap::updateAbnormalEffect));
        }
    }

    @Nested
    class Unsummon {
        @Test
        void unsummon_shouldWaitForTheEndOfTheCast() {
            final Trap trap = mock(Trap.class);
            when(trap.isCastingNow()).thenReturn(true, false);

            WorldLoopExtension.runInPass(new TrapUnsummonTask(trap)::run);
            verify(trap, never()).unSummon();

            WorldLoopExtension.passAfter(Duration.ofMillis(100));
            verify(trap).unSummon();
        }
    }

    private static Trap trap() {
        return new Trap(TestNpcs.template(), 0, LIFE_TIME);
    }
}
