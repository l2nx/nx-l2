/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoplay.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterAutoUseRepository extends ListCrudRepository<CharacterAutoUse, CharacterAutoUse.Key> {
    @Query("SELECT * FROM character_auto_uses WHERE character_id IN (:characterIds) ORDER BY position")
    List<CharacterAutoUse> findAllByCharacterIds(Collection<UUID> characterIds);
}
