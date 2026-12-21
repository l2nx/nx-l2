/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The state of an auctionable clan hall.
 *
 * @param ownerClanId {@code null} for none
 * @param paidUntil {@code null} for none
 */
@Table("clan_hall_states")
@Builder(toBuilder = true)
public record ClanHallState(@Id int clanHallId, UUID ownerClanId, Instant paidUntil, boolean paid) {}
