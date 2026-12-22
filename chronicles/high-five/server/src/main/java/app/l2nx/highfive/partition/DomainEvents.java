/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.event.DomainEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Publishes the facts of code that is no bean. */
@Component
public class DomainEvents {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ApplicationEventPublisher publisher = _ -> {};

    DomainEvents(ApplicationEventPublisher context) {
        publisher = context;
    }

    public static void publish(DomainEvent event) {
        WorldPartition.assertOwner();
        publisher.publishEvent(event);
    }
}
