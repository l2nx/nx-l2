/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("castle_door_upgrades")
@Builder(toBuilder = true)
public record CastleDoorUpgrade(@Id int doorId, int castleId, int hpRatio) {}
