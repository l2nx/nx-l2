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
    @Query("SELECT * FROM character_skill_saves WHERE character_id = :characterId ORDER BY class_index, buff_order")
    List<CharacterSkillSave> findAllByCharacterId(UUID characterId);

    /** Drops a skill from the saves of every offline character; loaded characters hold theirs in memory. */
    @Modifying
    @Query("""
        DELETE FROM character_skill_saves s
        USING characters c
        WHERE c.id = s.character_id AND c.online_status = 'OFFLINE' AND s.skill_id = :skillId\
        """)
    void deleteSkillOfOfflineCharacters(int skillId);

    @Modifying
    @Query("""
        DELETE FROM character_skill_saves s
        USING characters c
        WHERE c.id = s.character_id AND c.online_status = 'OFFLINE' AND s.skill_id = :skillId
          AND s.character_id NOT IN (:except)\
        """)
    void deleteSkillOfOfflineCharactersExcept(int skillId, Collection<UUID> except);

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
