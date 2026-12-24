/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import java.util.OptionalDouble;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What a {@link Loop} logs of a pass over its budget, for whoever reads the log of a server. */
public final class LongPassLine {
    private static final Pattern LINE = Pattern.compile("Loop \\S+ pass \\d+ took .*; on the CPU ([\\d.]+) ms;");

    private LongPassLine() {}

    /** @return empty for any other line */
    public static OptionalDouble cpuMillis(String line) {
        final Matcher matcher = LINE.matcher(line);
        return matcher.find() ? OptionalDouble.of(Double.parseDouble(matcher.group(1))) : OptionalDouble.empty();
    }
}
