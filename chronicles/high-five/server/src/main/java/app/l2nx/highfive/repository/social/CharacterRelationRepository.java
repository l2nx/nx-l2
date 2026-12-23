/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.social;

import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterRelationRepository extends ListCrudRepository<CharacterRelation, CharacterRelation.Key> {
    default List<CharacterRelation> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_relations WHERE character_id IN (:characterIds)")
    List<CharacterRelation> findAllByCharacterIds(Collection<UUID> characterIds);

    @Query("""
        SELECT target_character_id FROM character_relations
        WHERE character_id = :characterId AND relation = :relation\
        """)
    List<UUID> findTargets(UUID characterId, RelationType relation);

    /** Both sides in one statement: neither is ever stored without the other. */
    @Modifying
    @Query("""
        DELETE FROM character_relations
        WHERE relation = 'FRIEND' AND (character_id, target_character_id) IN ((:first, :second), (:second, :first))\
        """)
    void deleteFriendship(UUID first, UUID second);
}
