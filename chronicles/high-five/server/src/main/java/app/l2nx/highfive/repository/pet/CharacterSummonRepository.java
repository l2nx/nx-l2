/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.pet;

import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterSummonRepository extends ListCrudRepository<CharacterSummon, CharacterSummon.Key> {
    default List<CharacterSummon> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_summons WHERE character_id IN (:characterIds)")
    List<CharacterSummon> findAllByCharacterIds(Collection<UUID> characterIds);
}
