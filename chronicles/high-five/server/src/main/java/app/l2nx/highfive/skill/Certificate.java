/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import java.util.Comparator;

/**
 * What a subclass is certified for: one certificate at each of the levels 65, 70, 75 and 80.
 *
 * @param classIndex of the subclass
 */
public record Certificate(int level, int classIndex) implements Comparable<Certificate> {
    private static final Comparator<Certificate> ORDER =
            Comparator.comparingInt(Certificate::level).thenComparingInt(Certificate::classIndex);

    @Override
    public int compareTo(Certificate other) {
        return ORDER.compare(this, other);
    }
}
