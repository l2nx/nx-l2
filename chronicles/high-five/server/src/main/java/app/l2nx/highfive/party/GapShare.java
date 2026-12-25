/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a member of a party gets of its share of the experience.
 *
 * @param from levels below the highest member
 * @param to levels below the highest member
 */
public record GapShare(int from, int to, int percent) {
    private static final Pattern WRITTEN = Pattern.compile("(\\d{1,3})-(\\d{1,3}) (\\d{1,3})%");

    public GapShare {
        if (to < from) {
            throw new IllegalArgumentException("the levels %d-%d are none".formatted(from, to));
        }
    }

    /** @param written {@code 10-14 30%} for a third of the experience to who is 10 to 14 levels below */
    public static GapShare of(String written) {
        final Matcher parts = WRITTEN.matcher(written.trim());
        if (!parts.matches()) {
            throw new IllegalArgumentException("'" + written + "' names no levels and share, as 10-14 30% does");
        }
        return new GapShare(
                Integer.parseInt(parts.group(1)), Integer.parseInt(parts.group(2)), Integer.parseInt(parts.group(3)));
    }

    public boolean covers(int levels) {
        return (levels >= from) && (levels <= to);
    }
}
