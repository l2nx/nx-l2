/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import io.micrometer.core.instrument.Clock;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
class MassWorkSystem implements WorldSystem {
    private final MeterRegistry registry;
    private final Clock clock;

    MassWorkSystem(MeterRegistry registry) {
        this.registry = registry;
        clock = registry.config().clock();
    }

    @Override
    public void install(Loop loop) {
        final MassWork work = new MassWork(clock::monotonicTime);
        MassWork.swap(work);
        for (MassWork.Kind kind : MassWork.Kind.values()) {
            Gauge.builder("l2nx.mass.work.waiting", work, waiting -> waiting.waiting(kind))
                    .description("Pieces of mass work that wait for their turn")
                    .tag("kind", kind.name().toLowerCase(Locale.ROOT))
                    .register(registry);
        }
    }
}
