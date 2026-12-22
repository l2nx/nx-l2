/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clock;

import app.l2nx.engine.core.clock.GameClock;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Binds {@link ClockBridge} to a fixed clock that answers on any thread, through its package-private binding methods,
 * for tests and benchmarks that call legacy code outside a running pass.
 */
public final class FixedClockBinding implements AutoCloseable {
    private final ClockBridge.TimeSource previous;

    private FixedClockBinding(ClockBridge.TimeSource previous) {
        this.previous = previous;
    }

    public static FixedClockBinding bind(GameClock clock, Supplier<? extends RandomGenerator> random) {
        return new FixedClockBinding(ClockBridge.swap(new ClockBridge.FixedTimeSource(clock, random)));
    }

    /**
     * Binds the bridge as the server does, so game time and randomness come from the pass that asks, unless a test has
     * bound a clock already.
     */
    public static Optional<FixedClockBinding> bindLoopsIfUnbound(GameClock clock) {
        final ClockBridge.TimeSource previous = ClockBridge.swap(new ClockBridge.LoopTimeSource(clock));
        if (previous != null) {
            ClockBridge.swap(previous);
            return Optional.empty();
        }
        return Optional.of(new FixedClockBinding(null));
    }

    @Override
    public void close() {
        ClockBridge.swap(previous);
    }
}
