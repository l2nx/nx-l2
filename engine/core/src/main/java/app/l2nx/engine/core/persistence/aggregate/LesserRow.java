/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.util.ReflectionUtils;

/** What the database takes of a row it refuses, column by column; a row is a record. */
final class LesserRow {
    private LesserRow() {}

    /**
     * The row whole, if the database takes it after all; else all of it but one bad column; with more of them a base with
     * each column of the row the database takes. Columns a constraint ties together then stay as the base has them.
     *
     * @param bases rows that give the columns that are not taken; the first one the database takes is used
     * @return {@code null} when the database takes none of them
     */
    static <R> R of(R row, List<R> bases, Predicate<R> taken) {
        if (taken.test(row)) {
            return row;
        }
        for (R base : bases) {
            final R lesser = of(row, base, taken);
            if (lesser != null) {
                return lesser;
            }
        }
        return null;
    }

    private static <R> R of(R row, R base, Predicate<R> taken) {
        final RecordComponent[] columns = row.getClass().getRecordComponents();
        for (RecordComponent column : columns) {
            final R without = with(row, column, base);
            if (!without.equals(row) && taken.test(without)) {
                return without;
            }
        }
        if (!taken.test(base)) {
            return null;
        }

        R lesser = base;
        for (RecordComponent column : columns) {
            final R next = with(lesser, column, row);
            if (!next.equals(lesser) && taken.test(next)) {
                lesser = next;
            }
        }
        return lesser;
    }

    /** The columns of the row that the written one does not have, all of them when none is written. */
    static String missing(Object row, Object written) {
        return written == null
                ? row.toString()
                : Stream.of(row.getClass().getRecordComponents())
                        .filter(column -> !Objects.equals(value(row, column), value(written, column)))
                        .map(column -> column.getName() + '=' + value(row, column))
                        .collect(Collectors.joining(", "));
    }

    private static Object value(Object row, RecordComponent column) {
        ReflectionUtils.makeAccessible(column.getAccessor());
        return ReflectionUtils.invokeMethod(column.getAccessor(), row);
    }

    /** The row with one column of the other. */
    @SuppressWarnings("unchecked")
    private static <R> R with(R row, RecordComponent changed, R other) {
        final RecordComponent[] columns = row.getClass().getRecordComponents();
        final Object[] values = Stream.of(columns)
                .map(column -> value(column.getName().equals(changed.getName()) ? other : row, column))
                .toArray();
        try {
            final Constructor<?> constructor = row.getClass()
                    .getDeclaredConstructor(
                            Stream.of(columns).map(RecordComponent::getType).toArray(Class<?>[]::new));
            constructor.setAccessible(true);
            return (R) constructor.newInstance(values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
