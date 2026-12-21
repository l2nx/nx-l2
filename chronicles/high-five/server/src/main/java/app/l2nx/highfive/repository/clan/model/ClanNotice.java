/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param notice {@code null} when the clan wrote none
 */
@Table("clan_notices")
@Builder(toBuilder = true)
public record ClanNotice(@Id UUID clanId, boolean enabled, String notice) {}
