/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.olympiad.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A character that was ever hero.
 *
 * @param played hero of the current period
 * @param message {@code null} when the hero wrote none
 */
@Table("heroes")
@Builder(toBuilder = true)
public record HeroRow(
        @Id UUID characterId, int classId, int heroCount, boolean played, boolean claimed, String message) {}
