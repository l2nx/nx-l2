/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import io.micrometer.core.instrument.Clock;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
class MassWorkSystem implements WorldSystem {
    private final Clock clock;

    MassWorkSystem(MeterRegistry registry) {
        clock = registry.config().clock();
    }

    @Override
    public void install(Loop loop) {
        MassWork.swap(new MassWork(clock::monotonicTime));
    }
}
