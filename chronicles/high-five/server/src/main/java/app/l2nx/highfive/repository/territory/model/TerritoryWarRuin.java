/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.territory.model;

import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** A gate or a wall that has fallen in the war under way. */
@Table("territory_war_ruins")
@Builder(toBuilder = true)
public record TerritoryWarRuin(@Id int doorId) {}
