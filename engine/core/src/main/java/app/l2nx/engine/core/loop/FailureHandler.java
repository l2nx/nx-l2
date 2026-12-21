/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

/**
 * A failed task costs only itself: a {@link RuntimeException}, a {@link StackOverflowError} (unwound to the loop, so the
 * stack is whole again) or a {@link LinkageError} (a class that cannot load). Any other {@link Error} stops the loop.
 */
@FunctionalInterface
public interface FailureHandler {
    void onFailure(PassPhase phase, Object source, Throwable failure);
}
