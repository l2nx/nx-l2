/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.event.DomainEvent;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.event.SimpleApplicationEventMulticaster;
import org.springframework.context.support.AbstractApplicationContext;
import org.springframework.stereotype.Component;

/**
 * The event multicaster of the context. A failing listener of a {@link DomainEvent} is logged and counted: what happened
 * stays, and the other listeners run. Every other event keeps the rule of Spring, where a failure reaches the publisher.
 */
@Slf4j
@Component(AbstractApplicationContext.APPLICATION_EVENT_MULTICASTER_BEAN_NAME)
@RequiredArgsConstructor
class DomainEventMulticaster extends SimpleApplicationEventMulticaster {
    // The context creates its multicaster before any other bean.
    private final ObjectProvider<MeterRegistry> registry;

    @Override
    protected void invokeListener(ApplicationListener<?> listener, ApplicationEvent event) {
        if (!(event instanceof PayloadApplicationEvent<?> carrier)
                || !(carrier.getPayload() instanceof DomainEvent fact)) {
            super.invokeListener(listener, event);
            return;
        }
        try {
            super.invokeListener(listener, event);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("{} failed on {}", listener, fact, e);
            registry.getObject()
                    .counter(
                            "l2nx.engine.domain.event.failures",
                            "event",
                            fact.getClass().getSimpleName())
                    .increment();
        }
    }
}
