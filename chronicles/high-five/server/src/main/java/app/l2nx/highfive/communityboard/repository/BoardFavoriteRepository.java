/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard.repository;

import app.l2nx.highfive.communityboard.BoardFavorite;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.Repository;

/** Every statement names the character: the id of a favorite comes from the client. */
public interface BoardFavoriteRepository extends Repository<BoardFavorite, Integer> {
    int countByCharacterId(UUID characterId);

    /** Newest first. */
    @Query("SELECT * FROM bbs_favorites WHERE character_id = :characterId ORDER BY added_at DESC, id DESC")
    List<BoardFavorite> findAllByCharacterId(UUID characterId);

    /** @return {@code false} when the character has {@code limit} other favorites */
    @Modifying
    @Query("""
        INSERT INTO bbs_favorites (character_id, title, bypass, added_at)
        SELECT :characterId, :title, :bypass, :addedAt
        WHERE (SELECT count(*) FROM bbs_favorites WHERE character_id = :characterId AND bypass <> :bypass) < :limit
        ON CONFLICT (character_id, bypass) DO UPDATE SET title = EXCLUDED.title, added_at = EXCLUDED.added_at\
        """)
    boolean save(UUID characterId, String title, String bypass, Instant addedAt, int limit);

    @Modifying
    @Query("DELETE FROM bbs_favorites WHERE id = :id AND character_id = :characterId")
    void delete(int id, UUID characterId);
}
