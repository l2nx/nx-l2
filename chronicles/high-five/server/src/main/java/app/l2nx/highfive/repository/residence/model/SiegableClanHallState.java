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
 * @param ownerClanId {@code null} for none
 * @param nextSiegeAt {@code null} when none is stored
 */
@Table("siegable_clan_hall_states")
@Builder(toBuilder = true)
public record SiegableClanHallState(@Id int clanHallId, UUID ownerClanId, Instant nextSiegeAt) {}
