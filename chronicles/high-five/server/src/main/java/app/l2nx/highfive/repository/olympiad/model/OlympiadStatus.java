/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.olympiad.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The one status row of the olympiad.
 *
 * @param id always {@code 0}; boxed, since Spring Data JDBC takes a primitive {@code 0} for a key the database
 *     generates and leaves it out of the insert
 * @param olympiadEndsAt {@code null} when not scheduled, as the other two instants
 */
@Table("olympiad_status")
@Builder(toBuilder = true)
public record OlympiadStatus(
        @Id Integer id,
        int currentCycle,
        OlympiadPeriod period,
        Instant olympiadEndsAt,
        Instant validationEndsAt,
        Instant nextWeeklyChangeAt) {}
