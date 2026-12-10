/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence;

import java.sql.JDBCType;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.WritingConverter;
import org.springframework.data.jdbc.core.mapping.JdbcValue;

/**
 * Binds an {@link Instant} as an {@code OffsetDateTime} typed {@code TIMESTAMP_WITH_TIMEZONE}, bypassing
 * {@code java.sql.Timestamp} and the JVM zone; untyped, it binds as a plain {@code TIMESTAMP}, which pgjdbc rejects.
 */
public final class InstantConverters {
    private InstantConverters() {}

    public static List<Converter<?, ?>> all() {
        return List.of(new InstantToTimestampWithTimeZone());
    }

    @WritingConverter
    static final class InstantToTimestampWithTimeZone implements Converter<Instant, JdbcValue> {
        @Override
        public JdbcValue convert(Instant source) {
            return JdbcValue.of(source.atOffset(ZoneOffset.UTC), JDBCType.TIMESTAMP_WITH_TIMEZONE);
        }
    }
}
