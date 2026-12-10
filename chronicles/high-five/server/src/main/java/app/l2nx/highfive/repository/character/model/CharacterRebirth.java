/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.util.List;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_rebirths")
@Builder(toBuilder = true)
public record CharacterRebirth(@Id UUID characterId, int rebirthCount, List<Integer> selectedSkillIds) {
    public CharacterRebirth {
        selectedSkillIds = List.copyOf(selectedSkillIds);
    }
}
