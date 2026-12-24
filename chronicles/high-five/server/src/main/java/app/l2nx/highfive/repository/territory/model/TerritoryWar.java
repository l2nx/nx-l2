/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.territory.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** The last war or the next one. */
@Table("territory_wars")
@Builder(toBuilder = true)
public record TerritoryWar(@Id Instant beginsAt, Course course) {
    public enum Course {
        PLANNED,
        UNDER_WAY,
        OVER
    }
}
