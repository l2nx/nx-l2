/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.forum.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param content {@code null} for a post without text
 */
@Table("posts")
@Builder(toBuilder = true)
public record PostRow(@Id long id, int topicId, UUID characterId, String content, Instant createdAt) {}
