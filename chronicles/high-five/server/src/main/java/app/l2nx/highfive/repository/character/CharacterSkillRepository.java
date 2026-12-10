/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterSkill;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterSkillRepository extends ListCrudRepository<CharacterSkill, CharacterSkill.Key> {
    @Query("SELECT * FROM character_skills WHERE character_id = :characterId")
    List<CharacterSkill> findAllByCharacterId(UUID characterId);
}
