/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterScriptValueRepository
        extends ListCrudRepository<CharacterScriptValue, CharacterScriptValue.Key> {
    @Query("SELECT * FROM character_script_values WHERE character_id IN (:characterIds)")
    List<CharacterScriptValue> findAllByCharacterIds(Collection<UUID> characterIds);
}
