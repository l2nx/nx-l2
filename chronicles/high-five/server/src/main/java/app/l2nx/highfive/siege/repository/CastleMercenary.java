/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** A siege guard a castle lord hired with a mercenary ticket, spawned at its spot when the castle is besieged. */
@Table("castle_mercenaries")
@Builder(toBuilder = true)
public record CastleMercenary(@Id UUID id, int castleId, int npcId, int x, int y, int z, int heading) {}
