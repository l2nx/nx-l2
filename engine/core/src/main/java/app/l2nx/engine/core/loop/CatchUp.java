/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Tells when a loop keeps up with its clock after a long piece of work: a few passes in a row within the budget, none of
 * them with a timer that should have fired earlier.
 */
final class CatchUp {
    static final int STEADY_PASSES = 3;

    private final long limitNanos;
    private final Consumer<Optional<String>> outcome;
    private long startNanos;
    private boolean started;
    private int steady;

    CatchUp(long limitNanos, Consumer<Optional<String>> outcome) {
        this.limitNanos = limitNanos;
        this.outcome = outcome;
    }

    /**
     * @param lag what kept the pass from being steady, {@code null} for a steady one
     * @return whether the wait is over
     */
    boolean pass(long nowNanos, String lag) {
        if (!started) {
            started = true;
            startNanos = nowNanos;
        }
        steady = lag == null ? steady + 1 : 0;
        if (steady == STEADY_PASSES) {
            outcome.accept(Optional.empty());
            return true;
        }
        if ((lag != null) && (nowNanos - startNanos >= limitNanos)) {
            outcome.accept(Optional.of(lag));
            return true;
        }
        return false;
    }
}
