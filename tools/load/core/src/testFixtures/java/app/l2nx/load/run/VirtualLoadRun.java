/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.run;

import java.time.Instant;
import java.time.InstantSource;

/** A run whose time the test sets: no load bot waits for the machine, and the generator never lags. */
public final class VirtualLoadRun {
    private VirtualLoadRun() {}

    public static LoadRun startedAt(Instant startedAt) {
        return new LoadRun(new VirtualGeneratorLoops(), InstantSource.fixed(startedAt));
    }
}
