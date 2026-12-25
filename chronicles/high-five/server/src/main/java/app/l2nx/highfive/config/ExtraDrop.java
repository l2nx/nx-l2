/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** @param chance in percent */
public record ExtraDrop(int itemId, int min, int max, double chance) {
    private static final Pattern WRITTEN =
            Pattern.compile("(\\d{1,9})x(\\d{1,9})(?:-(\\d{1,9}))? (\\d{1,3}(?:\\.\\d{1,9})?)%");

    public ExtraDrop {
        if (max < min) {
            throw new IllegalArgumentException("item %d falls %d to %d times".formatted(itemId, min, max));
        }
    }

    /** @param written {@code 4356x1-2 100%} for one or two of item 4356 at each kill */
    public static ExtraDrop of(String written) {
        final Matcher parts = WRITTEN.matcher(written.trim());
        if (!parts.matches()) {
            throw new IllegalArgumentException(
                    "'" + written + "' names no item, amount and chance, as 4356x1-2 100% does");
        }
        final int min = Integer.parseInt(parts.group(2));
        return new ExtraDrop(
                Integer.parseInt(parts.group(1)),
                min,
                parts.group(3) == null ? min : Integer.parseInt(parts.group(3)),
                Double.parseDouble(parts.group(4)));
    }
}
