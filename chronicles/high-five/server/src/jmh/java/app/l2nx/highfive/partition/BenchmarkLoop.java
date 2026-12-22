/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;

/** Lets a benchmark of another package measure code of its package on a world loop of its own. */
public final class BenchmarkLoop {
    private BenchmarkLoop() {}

    /** @return the one before, to put back */
    public static Loop swap(Loop next) {
        return WorldPartition.swap(next);
    }
}
