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

/** A character a flag war attacker clan sends into the fight. Rows hold only their key. */
@Table("siegable_hall_flag_war_attacker_members")
public record FlagWarAttackerMember(@Id @Embedded.Nullable Key id) {
    @Builder(toBuilder = true)
    public record Key(int clanHallId, UUID clanId, UUID characterId) {}
}
