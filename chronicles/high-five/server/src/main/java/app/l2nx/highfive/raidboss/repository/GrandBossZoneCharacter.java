/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.boss.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** A character let into a grand boss zone; it may enter again after a restart. */
@Table("grand_boss_zone_characters")
public record GrandBossZoneCharacter(@Id @Embedded.Nullable Key id) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int zoneId) {}
}
