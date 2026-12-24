/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** @param numbers empty for every step of a started quest, {@code null} when it is completed */
record Steps(Set<Integer> numbers) {
    static final Steps ANY = new Steps(Set.of());
    static final Steps COMPLETED = new Steps(null);

    static Steps of(int step, int... more) {
        final Set<Integer> numbers = new HashSet<>();
        numbers.add(step);
        for (int other : more) {
            numbers.add(other);
        }
        return new Steps(numbers);
    }

    boolean include(QuestProgress progress) {
        return numbers == null
                ? progress.isCompleted()
                : progress.isStarted() && (numbers.isEmpty() || numbers.contains(progress.step()));
    }

    boolean overlap(Steps other) {
        if ((numbers == null) || (other.numbers == null)) {
            return numbers == other.numbers;
        }
        return numbers.isEmpty() || other.numbers.isEmpty() || !Collections.disjoint(numbers, other.numbers);
    }
}
