/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class InFlightAggregatesTest {
    private final InFlightAggregates inFlight = new InFlightAggregates();
    private final UUID aggregateId = EntityIds.next();

    @Nested
    class TryBegin {
        @Test
        void tryBegin_shouldRefuseAndBeginNothing_whenTheAggregateIsAlreadyInFlight() {
            final List<String> ran = new ArrayList<>();
            assertThat(inFlight.tryBegin(aggregateId)).isTrue();
            inFlight.whenIdle(aggregateId, () -> ran.add("save"));

            assertThat(inFlight.tryBegin(aggregateId)).isFalse();
            inFlight.end(aggregateId);

            assertThat(ran).containsExactly("save");
            assertThat(inFlight.isInFlight(aggregateId)).isFalse();
        }
    }

    @Nested
    class WhenIdle {
        @Test
        void whenIdle_shouldRunAtOnce_whenNothingIsInFlight() {
            final List<String> ran = new ArrayList<>();

            inFlight.whenIdle(aggregateId, () -> ran.add("save"));

            assertThat(ran).containsExactly("save");
        }

        @Test
        void whenIdle_shouldRunInArrivalOrder_afterTheTransactionEnded() {
            final List<String> ran = new ArrayList<>();
            inFlight.tryBegin(aggregateId);
            inFlight.whenIdle(aggregateId, () -> ran.add("save"));
            inFlight.whenIdle(aggregateId, () -> ran.add("logout"));
            assertThat(ran).isEmpty();

            inFlight.end(aggregateId);

            assertThat(ran).containsExactly("save", "logout");
        }

        @Test
        void end_shouldHoldTheLaterWorkUntilTheNextEnd_whenAQueuedTaskBeginsAWriteAgain() {
            final List<String> ran = new ArrayList<>();
            inFlight.tryBegin(aggregateId);
            inFlight.whenIdle(aggregateId, () -> {
                inFlight.tryBegin(aggregateId);
                ran.add("friend delete");
            });
            inFlight.whenIdle(aggregateId, () -> ran.add("load"));

            inFlight.end(aggregateId);
            assertThat(ran).containsExactly("friend delete");

            inFlight.end(aggregateId);
            assertThat(ran).containsExactly("friend delete", "load");
        }

        @Test
        void end_shouldRunTheHeldWorkBeforeWorkQueuedLater_whenAQueuedTaskBeginsAWriteAgain() {
            final List<String> ran = new ArrayList<>();
            inFlight.tryBegin(aggregateId);
            inFlight.whenIdle(aggregateId, () -> inFlight.tryBegin(aggregateId));
            inFlight.whenIdle(aggregateId, () -> ran.add("load"));
            inFlight.end(aggregateId);

            inFlight.whenIdle(aggregateId, () -> ran.add("logout save"));
            inFlight.end(aggregateId);

            assertThat(ran).containsExactly("load", "logout save");
        }

        @Test
        void end_shouldRunTheLaterWork_whenAnEarlierTaskFails() {
            final List<String> ran = new ArrayList<>();
            inFlight.tryBegin(aggregateId);
            inFlight.whenIdle(aggregateId, () -> {
                throw new IllegalStateException("broken");
            });
            inFlight.whenIdle(aggregateId, () -> ran.add("logout save"));

            inFlight.end(aggregateId);

            assertThat(ran).containsExactly("logout save");
            assertThat(inFlight.isInFlight(aggregateId)).isFalse();
        }

        @Test
        void whenIdle_shouldKeepAFailureFromTheCaller_whenItRunsAtOnce() {
            inFlight.whenIdle(aggregateId, () -> {
                throw new IllegalStateException("broken");
            });

            assertThat(inFlight.isInFlight(aggregateId)).isFalse();
        }
    }

    @Nested
    class Aggregates {
        @Test
        void aggregates_shouldListOnlyTheAggregatesInFlight() {
            final UUID other = EntityIds.next();
            inFlight.tryBegin(aggregateId);
            inFlight.tryBegin(other);
            inFlight.end(other);

            assertThat(inFlight.aggregates()).containsExactly(aggregateId);
        }
    }
}
