/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import java.util.Collections;
import java.util.Set;

/** @param numbers empty for every step */
record Steps(Set<Integer> numbers) {
    static final Steps ANY = new Steps(Set.of());

    boolean include(QuestProgress progress) {
        return progress.isStarted() && (numbers.isEmpty() || numbers.contains(progress.step()));
    }

    boolean overlap(Steps other) {
        return numbers.isEmpty() || other.numbers.isEmpty() || !Collections.disjoint(numbers, other.numbers);
    }
}
