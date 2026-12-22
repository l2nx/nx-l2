/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Builder;

/**
 * A changed row as the PostgreSQL output plugin {@code test_decoding} prints it.
 *
 * @param table with its schema
 * @param columns the whole row, of a deleted row only its primary key; {@code null} for an SQL {@code NULL}
 */
@Builder(toBuilder = true)
public record RowChange(String table, Kind kind, Map<String, String> columns) {
    private static final Pattern LINE = Pattern.compile("table (\\S+): (\\w+): (.*)");
    // An array type has brackets of its own: name[uuid[]]:'{}'.
    private static final Pattern COLUMN = Pattern.compile("(\\S+?)\\[.*?]:(?:'((?:[^']++|'')*+)'|(\\S+))(?: |$)");

    public enum Kind {
        INSERT,
        UPDATE,
        DELETE
    }

    public RowChange {
        columns = Collections.unmodifiableMap(new HashMap<>(columns));
    }

    public static RowChange parse(String line) {
        final Matcher change = LINE.matcher(line);
        if (!change.matches()) {
            throw new IllegalArgumentException("Not a row change: " + line);
        }
        final Map<String, String> columns = new HashMap<>();
        final Matcher column = COLUMN.matcher(change.group(3));
        while (column.find()) {
            columns.put(column.group(1), value(column.group(2), column.group(3)));
        }
        return builder()
                .table(change.group(1))
                .kind(Kind.valueOf(change.group(2)))
                .columns(columns)
                .build();
    }

    private static String value(String quoted, String bare) {
        if (quoted != null) {
            return quoted.replace("''", "'");
        }
        return bare.equals("null") ? null : bare;
    }
}
