/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import app.l2nx.network.test.RecordingExecutor;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class OutboundHandoffTest {
    private final OutboundHandoff handoff = new OutboundHandoff();
    private final RecordingExecutor first = new RecordingExecutor();
    private final RecordingExecutor second = new RecordingExecutor();

    @Nested
    class Wake {
        @Test
        void wake_shouldCloseTheHandoff() {
            handoff.open();

            handoff.wake();

            assertThat(handoff.isOpen()).isFalse();
        }

        @Test
        void wake_shouldWakeEachRecordedEventLoopOnce() {
            handoff.open();
            TestHandoffs.defer(handoff, first);
            TestHandoffs.defer(handoff, second);
            TestHandoffs.defer(handoff, first);

            handoff.wake();

            assertThat(first.immediate()).isEqualTo(1);
            assertThat(second.immediate()).isEqualTo(1);
        }

        @Test
        void wake_shouldForgetTheEventLoops_whenWokenOnce() {
            handoff.open();
            TestHandoffs.defer(handoff, first);

            handoff.wake();
            handoff.wake();

            assertThat(first.immediate()).isEqualTo(1);
        }

        @Test
        void wake_shouldWakeTheOthers_andThisOneAfterTheNextPass_whenWakingItFails() {
            first.failExecuteWith(new WakeFailure());
            handoff.open();
            TestHandoffs.defer(handoff, first);
            TestHandoffs.defer(handoff, second);

            handoff.wake();
            assertThat(second.immediate()).isEqualTo(1);

            first.failExecuteWith(null);
            handoff.open();
            TestHandoffs.defer(handoff, first);
            handoff.wake();
            assertThat(first.immediate()).isEqualTo(1);
        }

        @Test
        void wake_shouldLeaveOneWakeUpToTheSender_whenAThreadWakesForIt() {
            final RecordingExecutor waker = new RecordingExecutor();
            handoff.wakeOn(waker);
            handoff.open();
            TestHandoffs.defer(handoff, first);
            TestHandoffs.defer(handoff, second);

            handoff.wake();

            assertThat(waker.immediate()).isEqualTo(1);
            assertThat(first.immediate() + second.immediate()).isZero();
            waker.runAll();
            assertThat(first.immediate()).isEqualTo(1);
            assertThat(second.immediate()).isEqualTo(1);
        }

        @Test
        void wake_shouldNotWakeAgain_untilTheEventLoopStartsOnItsBatches() {
            for (int pass = 0; pass < 3; pass++) {
                handoff.open();
                TestHandoffs.defer(handoff, first);
                TestHandoffs.defer(handoff, second);
                handoff.wake();
                second.runAll();
            }

            assertThat(first.immediate()).as("stands still").isEqualTo(1);
            assertThat(second.immediate()).as("as if nothing was wrong").isEqualTo(3);
        }

        @Test
        void wake_shouldWakeTheOthers_whenOneEventLoopRejects() {
            first.reject();
            handoff.open();
            TestHandoffs.defer(handoff, first);
            TestHandoffs.defer(handoff, second);

            assertThatCode(handoff::wake).doesNotThrowAnyException();
            assertThat(second.immediate()).isEqualTo(1);
        }
    }

    private static final class WakeFailure extends Error {
        WakeFailure() {
            super("wake-up failure");
        }
    }
}
