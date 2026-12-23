/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.olympiad.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** The noblesse gate passes a noble has earned in a period and not yet taken from the Olympiad manager. */
@Table("olympiad_passes")
@Builder(toBuilder = true)
public record OlympiadPasses(@Id UUID characterId, long passes) {}
