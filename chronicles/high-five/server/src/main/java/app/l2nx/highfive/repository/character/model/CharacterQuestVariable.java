/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** A variable of a quest of the character; the variable {@code <state>} holds the state of the quest itself. */
@Table("character_quests")
@Builder(toBuilder = true)
public record CharacterQuestVariable(@Id @Embedded.Nullable Key id, String content) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, String questName, String name) {}
}
