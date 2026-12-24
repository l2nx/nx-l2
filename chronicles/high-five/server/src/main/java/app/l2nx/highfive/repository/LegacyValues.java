/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.repository;

import app.l2nx.engine.core.identity.IdentityRegistry;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;

/** Legacy callers use 0, -1 and "" for "no value"; the schema stores NULL. */
public final class LegacyValues {
    private LegacyValues() {}

    public static String textOrNull(String value) {
        return StringUtils.isBlank(value) ? null : value;
    }

    public static Integer nullIfZero(int value) {
        return value == 0 ? null : value;
    }

    public static int zeroIfNull(Integer value) {
        return value == null ? 0 : value;
    }

    public static Integer positiveOrNull(int value) {
        return value > 0 ? value : null;
    }

    /**
     * @return {@code null} for the legacy epoch-millisecond "not set" values {@code 0} and {@code -1}
     */
    public static Instant instantOrNull(long epochMillis) {
        return epochMillis > 0 ? Instant.ofEpochMilli(epochMillis) : null;
    }

    public static long epochMillisOrZero(Instant instant) {
        return instant == null ? 0 : instant.toEpochMilli();
    }

    public static int handleOrZero(IdentityRegistry registry, UUID id) {
        return id == null ? 0 : registry.handleOf(id);
    }

    public static int handleOrZero(IdentityRegistry registry, ResultSet rs, String column) throws SQLException {
        return handleOrZero(registry, rs.getObject(column, UUID.class));
    }
}
