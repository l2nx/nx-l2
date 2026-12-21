/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.olympiad.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** A noble as the last olympiad period ended it: the ranks, passes and monthly leaderboard of the period read it. */
@Table("olympiad_nobles_eom")
@Builder(toBuilder = true)
public record OlympiadNobleSnapshot(
        @Id UUID characterId,
        int classId,
        int olympiadPoints,
        int competitionsDone,
        int competitionsWon,
        int competitionsLost,
        int competitionsDrawn) {}
