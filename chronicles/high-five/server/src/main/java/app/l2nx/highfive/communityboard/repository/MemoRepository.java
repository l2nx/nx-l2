/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard.repository;

import app.l2nx.highfive.communityboard.Memo;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.Repository;

/** Every statement names the account: the id of a memo comes from the client. */
public interface MemoRepository extends Repository<Memo, Integer> {
    int countByAccountId(UUID accountId);

    /** Newest first. */
    @Query("SELECT * FROM memos WHERE account_id = :accountId ORDER BY id DESC LIMIT :limit OFFSET :offset")
    List<Memo> findPage(UUID accountId, int limit, int offset);

    Optional<Memo> findByIdAndAccountId(int id, UUID accountId);

    /** @return {@code false} when the account has {@code limit} memos */
    @Modifying
    @Query("""
        INSERT INTO memos (account_id, title, content, created_at)
        SELECT :accountId, :title, :content, :createdAt
        WHERE (SELECT count(*) FROM memos WHERE account_id = :accountId) < :limit\
        """)
    boolean insert(UUID accountId, String title, String content, Instant createdAt, int limit);

    @Modifying
    @Query("UPDATE memos SET content = :content WHERE id = :id AND account_id = :accountId")
    void updateContent(int id, UUID accountId, String content);

    @Modifying
    @Query("DELETE FROM memos WHERE id = :id AND account_id = :accountId")
    void delete(int id, UUID accountId);
}
