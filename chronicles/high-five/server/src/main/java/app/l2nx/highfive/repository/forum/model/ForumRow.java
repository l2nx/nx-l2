/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.forum.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A community board forum; the owner column matches the type: a clan, a mail (character) or a memo (account) forum.
 *
 * @param parentId {@code null} for a root forum
 * @param name {@code null} for an owned forum
 */
@Table("forums")
@Builder(toBuilder = true)
public record ForumRow(
        @Id int id,
        Integer parentId,
        String name,
        ForumType forumType,
        ForumPermission permission,
        UUID clanId,
        UUID characterId,
        UUID accountId) {}
