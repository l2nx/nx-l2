/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import lombok.experimental.UtilityClass;

/** A time as PostgreSQL writes it: a fraction without its last zeros, and an offset without minutes. */
@UtilityClass
class DatabaseTime {
    private static final DateTimeFormatter FORMAT = new DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd HH:mm:ss")
            .appendFraction(ChronoField.MICRO_OF_SECOND, 0, 6, true)
            .appendPattern("X")
            .toFormatter();

    static Instant parse(String time) {
        return OffsetDateTime.parse(time, FORMAT).toInstant();
    }
}
