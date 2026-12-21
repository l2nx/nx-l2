/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan.model;

import java.util.UUID;
import lombok.Builder;

/**
 * Keyed by its natural key: the table's surrogate id is never read, so the skill's writer matches rows by this key.
 */
@Builder(toBuilder = true)
public record ClanSkill(Key id, int skillLevel) {
    /**
     * @param pledgeType the sub-unit the skill belongs to; {@code -2} for a clan-wide skill, stored as {@code NULL},
     *     {@code 0} for the main clan squad
     */
    @Builder(toBuilder = true)
    public record Key(UUID clanId, int skillId, int pledgeType) {}
}
