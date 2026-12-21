/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.olympiad.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** A noble of the running olympiad period. */
@Table("olympiad_nobles")
@Builder(toBuilder = true)
public record OlympiadNoble(
        @Id UUID characterId,
        int classId,
        int olympiadPoints,
        int competitionsDone,
        int competitionsWon,
        int competitionsLost,
        int competitionsDrawn,
        int competitionsDoneWeek,
        int competitionsDoneWeekClassed,
        int competitionsDoneWeekNonClassed,
        int competitionsDoneWeekTeam) {}
