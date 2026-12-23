/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import java.util.List;
import java.util.stream.Stream;

/**
 * A part of a list that changes while the player leafs through it. A page behind the end is empty.
 *
 * @param total how many the whole list has now
 */
public record Page<T>(int total, List<T> rows) {
    public Page {
        rows = List.copyOf(rows);
    }

    /** @param number of the page, from 1; a smaller one is the first */
    static <T> Page<T> of(Stream<T> all, int number, int size) {
        final List<T> found = all.toList();
        final long from = Math.min((Math.max(number, 1) - 1L) * size, found.size());
        return new Page<>(found.size(), found.stream().skip(from).limit(size).toList());
    }
}
