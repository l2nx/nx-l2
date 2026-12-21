/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A cursed weapon in play.
 *
 * @param holderKarma the holder's karma before the weapon, given back when it leaves him; as {@code holderPkKills}
 */
@Table("cursed_weapons")
@Builder(toBuilder = true)
public record CursedWeaponRow(
        @Id int itemTemplateId, UUID characterId, int holderKarma, int holderPkKills, int killCount, Instant endsAt) {}
