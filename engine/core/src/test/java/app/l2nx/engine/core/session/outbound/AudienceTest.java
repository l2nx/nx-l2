/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.logging.RecordedLogs;
import io.micrometer.core.instrument.MockClock;
import io.micrometer.core.instrument.simple.SimpleConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class AudienceTest {
    record Said(String text) implements ViewEvent {}

    @Test
    void emit_shouldDeliverTheEventToEveryPort() {
        final Said said = new Said("hi");
        final List<RecordingPort> ports = List.of(new RecordingPort(), new RecordingPort(), new RecordingPort());

        Audience.emit(said, ports::forEach);

        assertThat(ports).allSatisfy(port -> assertThat(port.events()).containsExactly(said));
    }

    @Nested
    class AFailure {
        private static final Instant START = Instant.parse("2026-12-24T12:00:00Z");

        // By the real clock a pass on a slow machine is over its budget, and the loop logs that as well.
        private final SimpleMeterRegistry registry = new SimpleMeterRegistry(SimpleConfig.DEFAULT, new MockClock());
        private final Loop loop =
                new Loop("test", new ManualGameClock(START, ZoneOffset.UTC), 1L, EngineProperties.defaults(), registry);
        private final RecordingPort other = new RecordingPort();
        private final List<String> done = new ArrayList<>();

        private double failures(PassPhase phase) {
            return registry.get("l2nx.engine.failures")
                    .tag("phase", phase.tag())
                    .counter()
                    .count();
        }

        @Test
        void emit_shouldReachTheOthers_andLetTheCallerGoOn_whenOnePortFails() {
            final Said said = new Said("hi");
            final ClientPort broken = new ClientPort() {
                @Override
                public void emit(ViewEvent event) {
                    throw new IllegalStateException("no client any more");
                }

                @Override
                public void emitAndClose(ViewEvent event) {}
            };

            loop.offer(_ -> {
                Audience.emit(said, List.of(broken, other)::forEach);
                done.add("the blow");
            });
            loop.runPass(START.toEpochMilli());

            assertThat(other.events()).containsExactly(said);
            assertThat(done).containsExactly("the blow");
            assertThat(failures(PassPhase.INBOX)).isEqualTo(1);
        }

        @Test
        void emit_shouldLetTheCallerGoOn_whenTheReceiversCannotBeFound() {
            loop.addHook(PassPhase.REPLICATION, (_, _) -> {
                Audience.emit(new Said("hi"), _ -> {
                    throw new ClassCastException("no address");
                });
                done.add("the rest of the pass");
            });
            loop.runPass(START.toEpochMilli());

            assertThat(done).containsExactly("the rest of the pass");
            assertThat(failures(PassPhase.REPLICATION)).isEqualTo(1);
        }

        /** One player who leaves a crowd may cost hundreds of them. */
        @Test
        void emit_shouldCountEveryFailure_andLogOneOfAKind() {
            final String thread = Thread.currentThread().getName();
            try (RecordedLogs logs = RecordedLogs.of(Loop.class)) {
                loop.offer(_ -> {
                    for (int i = 0; i < 5; i++) {
                        Audience.emit(new Said("hi"), _ -> {
                            throw new ClassCastException("no address");
                        });
                    }
                });
                loop.runPass(START.toEpochMilli());

                assertThat(logs.events())
                        .filteredOn(event -> event.getThreadName().equals(thread))
                        .singleElement()
                        .satisfies(
                                event -> assertThat(event.getFormattedMessage()).contains(Said.class.getName()));
            }
            assertThat(failures(PassPhase.INBOX)).isEqualTo(5);
        }

        /** Nobody would count it there. */
        @Test
        void emit_shouldThrow_offALoop() {
            assertThatThrownBy(() -> Audience.emit(new Said("hi"), _ -> {
                        throw new IllegalStateException("walk failed");
                    }))
                    .hasMessage("walk failed");
        }
    }
}
