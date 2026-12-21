/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import java.util.Objects;
import lombok.Builder;

/**
 * @param key which of the handler's entries this is, for its {@code isCurrent}; 0 when it does not tell them apart
 * @param period 0 for a one-shot entry; otherwise a fixed-rate entry, armed again on its period grid after each run
 */
@Builder(toBuilder = true)
public record TimerSpec(TimerHandler handler, int key, int generation, long period) {
    public TimerSpec {
        Objects.requireNonNull(handler, "handler");
        if (period < 0) {
            throw new IllegalArgumentException("Timer period must not be negative: " + period);
        }
    }
}
