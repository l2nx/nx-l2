/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A clan registered for a flag war siege of a clan hall.
 *
 * @param allyNpcId {@code null} until the clan leader picks the allied NPC
 */
@Table("siegable_hall_flag_war_attackers")
@Builder(toBuilder = true)
public record FlagWarAttacker(@Id @Embedded.Nullable Key id, int flagNpcId, Integer allyNpcId) {
    @Builder(toBuilder = true)
    public record Key(int clanHallId, UUID clanId) {}
}
