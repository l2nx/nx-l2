/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

/**
 * Tells when a loop keeps up with its clock after a long piece of work: a few passes in a row within the budget, none of
 * them with a timer that should have fired earlier.
 */
@Slf4j
final class CatchUp {
    static final int STEADY_PASSES = 3;

    private final long askedInPass;
    private final long limitNanos;
    private final Consumer<Optional<String>> outcome;
    private long startNanos;
    private int passes;
    private int steady;

    /** @param askedInPass does not count: the work to catch up with was done in it */
    CatchUp(long askedInPass, long limitNanos, Consumer<Optional<String>> outcome) {
        this.askedInPass = askedInPass;
        this.limitNanos = limitNanos;
        this.outcome = outcome;
    }

    /**
     * @param nowNanos the end of the pass
     * @param lag what kept the pass from being steady, {@code null} for a steady one
     * @return whether the wait is over
     */
    boolean pass(long pass, long nowNanos, long durationNanos, String lag) {
        if (pass == askedInPass) {
            return false;
        }
        if (passes == 0) {
            startNanos = nowNanos - durationNanos;
        }
        passes++;
        steady = lag == null ? steady + 1 : 0;
        if (steady == STEADY_PASSES) {
            log.info(
                    "The loop has caught up in {} passes and {} ms",
                    passes,
                    TimeUnit.NANOSECONDS.toMillis(nowNanos - startNanos));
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
