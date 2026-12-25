/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** So many of one item, as a setting names them. */
public record ItemAmount(int itemId, int amount) {
    private static final Pattern WRITTEN = Pattern.compile("(\\d{1,9})x(\\d{1,9})");

    /** @param written {@code 13722x50} for 50 of item 13722 */
    public static ItemAmount of(String written) {
        final Matcher parts = WRITTEN.matcher(written.trim());
        if (!parts.matches()) {
            throw new IllegalArgumentException("'" + written + "' names no item and its amount, as 13722x50 does");
        }
        return new ItemAmount(Integer.parseInt(parts.group(1)), Integer.parseInt(parts.group(2)));
    }
}
