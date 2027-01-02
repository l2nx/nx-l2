/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

/** The days of an event, as its file writes them. */
record EventPeriod(LocalDate first, LocalDate last) {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MM yyyy", Locale.US);
    private static final Pattern ONCE = Pattern.compile("\\d\\d \\d\\d \\d{4}-\\d\\d \\d\\d \\d{4}");
    private static final Pattern EVERY_YEAR = Pattern.compile("\\d\\d \\d\\d-\\d\\d \\d\\d");

    EventPeriod {
        if (!first.isBefore(last)) {
            throw new IllegalArgumentException("a period ends after it has begun, not " + first + " to " + last);
        }
    }

    /** @param text {@code 21 12 2026-11 01 2027}, or {@code 21 12-11 01} for every year, then the one that is not over */
    static EventPeriod of(String text, LocalDate today) {
        final int middle = text.indexOf('-');
        if (ONCE.matcher(text).matches()) {
            return new EventPeriod(day(text.substring(0, middle)), day(text.substring(middle + 1)));
        }
        if (!EVERY_YEAR.matcher(text).matches()) {
            throw new IllegalArgumentException(
                    "a period is written as 21 12 2026-11 01 2027 or, for every year, as 21 12-11 01, not " + text);
        }

        final String begin = text.substring(0, middle);
        final String end = text.substring(middle + 1);
        final int year = today.getYear();
        // Over the turn of the year it ends in the next one.
        final int turn = day(begin, year).isAfter(day(end, year)) ? 1 : 0;
        final int from = today.isAfter(day(end, year)) ? year : year - turn;
        return new EventPeriod(day(begin, from), day(end, from + turn));
    }

    /** @return the part of this period in which monsters drop the things of the event */
    EventPeriod part(String text) {
        EventPeriod part = of(text, first);
        if (part.last.isBefore(first) && EVERY_YEAR.matcher(text).matches()) {
            part = of(text, first.plusYears(1).withDayOfYear(1));
        }
        if (part.first.isBefore(first) || part.last.isAfter(last)) {
            throw new IllegalArgumentException("the days of the drop, " + text + ", are not within those of the event");
        }
        return part;
    }

    private static LocalDate day(String dayAndMonth, int year) {
        return day(dayAndMonth + " " + year);
    }

    private static LocalDate day(String text) {
        try {
            return LocalDate.parse(text, DAY);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("there is no day " + text, e);
        }
    }
}
