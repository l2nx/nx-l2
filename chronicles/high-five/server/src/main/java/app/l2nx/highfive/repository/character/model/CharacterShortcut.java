/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param targetId the skill, action, macro, recipe or bookmark id; {@code null} for an {@code ITEM} shortcut
 * @param itemId the item instance of an {@code ITEM} shortcut, {@code null} for the other types
 * @param skillLevel set for a {@code SKILL} shortcut only
 */
@Table("character_shortcuts")
@Builder(toBuilder = true)
public record CharacterShortcut(
        @Id @Embedded.Nullable Key id, ShortcutType shortcutType, Integer targetId, UUID itemId, Integer skillLevel) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int classIndex, int page, int slot) {}
}
