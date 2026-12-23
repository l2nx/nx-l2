/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import java.time.Duration;

public final class LoopSettings {
    private LoopSettings() {}

    /**
     * The defaults with room for every due timer: the deadline budget is real time, and a slow machine would spend it and
     * put due timers off to the next pass.
     */
    public static EngineProperties unhurried() {
        return EngineProperties.defaults().toBuilder()
                .deadlineBudget(Duration.ofDays(1))
                .inputBudget(Duration.ofDays(1))
                .build();
    }
}
