/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import java.util.function.Function;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** Offers nothing but the step, so a registration that forgets it does not compile. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class StepChoice<T> {
    private final Function<Steps, T> next;

    public T atStep(int step, int... more) {
        return next.apply(Steps.of(step, more));
    }

    /** At every step of a started quest. */
    public T atAnyStep() {
        return next.apply(Steps.ANY);
    }
}
