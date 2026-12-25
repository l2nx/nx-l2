/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** How many times as much of one item. */
public record ItemRate(int itemId, float rate) {
    private static final Pattern WRITTEN = Pattern.compile("(\\d{1,9})x(\\d{1,9}(?:\\.\\d{1,9})?)");

    /** @param written {@code 57x1.5} for one and a half times as much of item 57 */
    public static ItemRate of(String written) {
        final Matcher parts = WRITTEN.matcher(written.trim());
        if (!parts.matches()) {
            throw new IllegalArgumentException("'" + written + "' names no item and its rate, as 57x1.5 does");
        }
        return new ItemRate(Integer.parseInt(parts.group(1)), Float.parseFloat(parts.group(2)));
    }

    /** @return {@code null} when none is for that item */
    static @Nullable Float rateOf(List<ItemRate> rates, int itemId) {
        for (ItemRate rate : rates) {
            if (rate.itemId() == itemId) {
                return rate.rate();
            }
        }
        return null;
    }
}
