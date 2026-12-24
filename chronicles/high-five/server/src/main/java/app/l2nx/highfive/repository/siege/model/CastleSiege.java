/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A siege under way.
 *
 * @param firstOwnerClanId who held the castle at its begin, {@code null} for nobody
 */
@Table("castle_sieges")
@Builder(toBuilder = true)
public record CastleSiege(@Id int castleId, Instant beganAt, UUID firstOwnerClanId) {}
