/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** The points a character won on one raid boss since the weekly reset. */
@Table("character_raid_points")
@Builder(toBuilder = true)
public record CharacterRaidPoint(@Id @Embedded.Nullable Key id, int points) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int npcId) {}
}
