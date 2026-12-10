/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterHenna;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterHennaRepository extends ListCrudRepository<CharacterHenna, CharacterHenna.Key> {
    @Query("SELECT * FROM character_hennas WHERE character_id = :characterId ORDER BY slot")
    List<CharacterHenna> findAllByCharacterId(UUID characterId);
}
