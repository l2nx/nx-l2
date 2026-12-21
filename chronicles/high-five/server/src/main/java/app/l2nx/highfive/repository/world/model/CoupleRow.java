/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.world.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param marriedAt {@code null} while only engaged
 */
@Table("couples")
@Builder(toBuilder = true)
public record CoupleRow(
        @Id long id, UUID firstCharacterId, UUID secondCharacterId, Instant engagedAt, Instant marriedAt) {}
