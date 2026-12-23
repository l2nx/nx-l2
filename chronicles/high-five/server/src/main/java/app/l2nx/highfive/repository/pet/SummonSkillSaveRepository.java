/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.pet;

import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface SummonSkillSaveRepository
        extends ListCrudRepository<CharacterSummonSkillSave, CharacterSummonSkillSave.Key> {
    default List<CharacterSummonSkillSave> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("""
        SELECT * FROM character_summon_skill_saves
        WHERE character_id IN (:characterIds)
        ORDER BY class_index, summon_skill_id, buff_index\
        """)
    List<CharacterSummonSkillSave> findAllByCharacterIds(Collection<UUID> characterIds);
}
