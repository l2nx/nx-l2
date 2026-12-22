/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** @param bypass the command that opens the page */
@Table("bbs_favorites")
@Builder(toBuilder = true)
public record BoardFavorite(@Id Integer id, UUID characterId, String title, String bypass, Instant addedAt) {}
