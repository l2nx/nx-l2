/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** A clan registered for the Rainbow Springs Chateau siege with the War Decrees it handed in. */
@Table("rainbow_springs_attackers")
@Builder(toBuilder = true)
public record RainbowSpringsAttacker(@Id UUID clanId, long warDecreeCount) {}
