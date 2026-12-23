/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterSkillSaveRepository extends ListCrudRepository<CharacterSkillSave, CharacterSkillSave.Key> {
    /** @return the saves of every class, each class in the order its effects are given back */
    default List<CharacterSkillSave> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_skill_saves WHERE character_id IN (:characterIds) ORDER BY class_index, buff_order")
    List<CharacterSkillSave> findAllByCharacterIds(Collection<UUID> characterIds);

    @Modifying
    @Query("DELETE FROM character_skill_saves WHERE skill_id = :skillId")
    void deleteSkillOfOfflineCharacters(int skillId);

    @Modifying
    @Query("""
        DELETE FROM character_skill_saves
        WHERE skill_id = :skillId AND character_id NOT IN (:except)\
        """)
    void deleteSkillOfOfflineCharactersExcept(int skillId, Collection<UUID> except);

    /** @param except the characters in memory, whose own save drops it */
    default void deleteSkillOfOfflineCharacters(int skillId, Collection<UUID> except) {
        if (except.isEmpty()) {
            deleteSkillOfOfflineCharacters(skillId);
        } else {
            deleteSkillOfOfflineCharactersExcept(skillId, except);
        }
    }

    @Modifying
    @Query("DELETE FROM character_skill_saves WHERE character_id = :characterId AND skill_id = :skillId")
    void deleteSkill(UUID characterId, int skillId);

    @Modifying
    @Query("DELETE FROM character_skill_saves WHERE restore_type = 'REUSE' AND reuse_ends_at <= :now")
    void deleteExpiredReuse(Instant now);
}
