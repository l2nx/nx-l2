/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.engine.core.event.DomainEvent;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;

class DomainEventMulticasterTest {
    private static final RuntimeException FAILURE = new IllegalStateException("broken listener");

    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private final MeterRegistry registry = new SimpleMeterRegistry();
    private final Listeners listeners = new Listeners();

    @BeforeEach
    void start() {
        context.registerBean(MeterRegistry.class, () -> registry);
        context.registerBean(Listeners.class, () -> listeners);
        context.register(DomainEventMulticaster.class);
        context.refresh();
    }

    @AfterEach
    void stop() {
        context.close();
    }

    @Nested
    class InvokeListener {
        @Test
        void invokeListener_shouldRunTheOthersAndCountTheFailure_whenAListenerOfADomainEventFails() {
            context.publishEvent(new Fact());

            assertThat(listeners.heard).containsExactly("fact");
            assertThat(registry.get("l2nx.engine.domain.event.failures")
                            .tag("event", "Fact")
                            .counter()
                            .count())
                    .isEqualTo(1);
        }

        @Test
        void invokeListener_shouldFailThePublisher_whenAListenerOfAnotherEventFails() {
            assertThatThrownBy(() -> context.publishEvent("other")).isSameAs(FAILURE);
        }
    }

    private record Fact() implements DomainEvent {}

    static class Listeners {
        private final List<String> heard = new ArrayList<>();

        @EventListener
        @Order(1)
        void fail(Fact fact) {
            throw FAILURE;
        }

        @EventListener
        @Order(2)
        void hear(Fact fact) {
            heard.add("fact");
        }

        @EventListener
        void fail(String other) {
            throw FAILURE;
        }
    }
}
