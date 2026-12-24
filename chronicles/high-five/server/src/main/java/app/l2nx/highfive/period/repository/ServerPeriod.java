/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.period.repository;

import app.l2nx.highfive.period.Period;
import app.l2nx.highfive.period.PeriodKind;
import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("server_periods")
@Builder(toBuilder = true)
public record ServerPeriod(@Id PeriodKind kind, Instant beginsAt, Instant endsAt) {
    public static ServerPeriod of(PeriodKind kind, Period period) {
        return new ServerPeriod(kind, instantOrNull(period.beginsAt()), instantOrNull(period.endsAt()));
    }

    public Period period() {
        return new Period(millisOrZero(beginsAt), millisOrZero(endsAt));
    }

    private static Instant instantOrNull(long millis) {
        return millis == 0 ? null : Instant.ofEpochMilli(millis);
    }

    private static long millisOrZero(Instant instant) {
        return instant == null ? 0 : instant.toEpochMilli();
    }
}
