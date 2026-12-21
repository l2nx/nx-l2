/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("fort_door_upgrades")
@Builder(toBuilder = true)
public record FortDoorUpgrade(@Id int doorId, int fortId, int hp, int pDef, int mDef) {}
