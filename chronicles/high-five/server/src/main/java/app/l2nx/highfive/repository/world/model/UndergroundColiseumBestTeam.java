/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.world.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** The team that won an arena of the coliseum most often in a row. */
@Table("underground_coliseum_best_teams")
@Builder(toBuilder = true)
public record UndergroundColiseumBestTeam(@Id int arenaId, UUID leaderCharacterId, int wins) {}
