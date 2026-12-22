/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.communityboard.repository.MemoRepository;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.Builder;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/** The private notes of an account. Answers come on the world loop; a player whose query fails gets a message instead. */
@Component
@SingleWriter
public class Memos {
    public static final int MAX_PER_ACCOUNT = 50;
    static final int PER_PAGE = 12;
    static final int MAX_TITLE_LENGTH = 64;
    static final int MAX_CONTENT_LENGTH = 4096;

    private static Memos instance;

    private final MemoRepository memos;
    private final OwnerQueries queries;

    Memos(MemoRepository memos, OwnerQueries queries) {
        this.memos = memos;
        this.queries = queries;
        instance = this;
    }

    // TODO (#41): callers receive the bean through their constructor.
    public static Memos getInstance() {
        WorldPartition.assertOwner();
        final Memos bound = instance;
        if (bound == null) {
            throw new IllegalStateException("Memos is not bound: the Spring context has not created it");
        }
        return bound;
    }

    /** @param page from 1 */
    public void list(Player player, int page, Consumer<MemoPage> shown) {
        WorldPartition.assertOwner();
        final UUID accountId = player.getAccountId();
        queries.run(player, accountId, () -> page(accountId, page), shown);
    }

    /** @param found empty when the account has no such memo */
    public void find(Player player, int id, Consumer<Optional<Memo>> found) {
        WorldPartition.assertOwner();
        final UUID accountId = player.getAccountId();
        queries.run(player, accountId, () -> memos.findByIdAndAccountId(id, accountId), found);
    }

    /**
     * @param title not blank; cut to the limit, as the content is
     * @param created {@code false} when the account has {@link #MAX_PER_ACCOUNT} memos
     */
    public void create(Player player, String title, String content, Consumer<Boolean> created) {
        WorldPartition.assertOwner();
        final UUID accountId = player.getAccountId();
        final String storedTitle = StringUtils.truncate(title.strip(), MAX_TITLE_LENGTH);
        final String storedContent = storedContent(content);
        final Instant now = ClockBridge.wallClock().instant();
        queries.run(
                player,
                accountId,
                () -> memos.insert(accountId, storedTitle, storedContent, now, MAX_PER_ACCOUNT),
                created);
    }

    /** @param edited the memo as it is stored now, empty when the account has no such memo */
    public void edit(Player player, int id, String content, Consumer<Optional<Memo>> edited) {
        WorldPartition.assertOwner();
        final UUID accountId = player.getAccountId();
        final String storedContent = storedContent(content);
        queries.run(
                player,
                accountId,
                () -> {
                    memos.updateContent(id, accountId, storedContent);
                    return memos.findByIdAndAccountId(id, accountId);
                },
                edited);
    }

    /** @param shown the first page of what is left */
    public void delete(Player player, int id, Consumer<MemoPage> shown) {
        WorldPartition.assertOwner();
        final UUID accountId = player.getAccountId();
        queries.run(
                player,
                accountId,
                () -> {
                    memos.delete(id, accountId);
                    return page(accountId, 1);
                },
                shown);
    }

    private MemoPage page(UUID accountId, int asked) {
        final int pages = Math.max(1, Math.ceilDiv(memos.countByAccountId(accountId), PER_PAGE));
        final int page = Math.clamp(asked, 1, pages);
        return MemoPage.builder()
                .memos(memos.findPage(accountId, PER_PAGE, PER_PAGE * (page - 1)))
                .page(page)
                .pages(pages)
                .build();
    }

    private static String storedContent(String content) {
        return StringUtils.truncate(StringUtils.trimToNull(content), MAX_CONTENT_LENGTH);
    }

    /** @param page the page shown, which is the last one when a later one was asked for */
    @Builder(toBuilder = true)
    public record MemoPage(List<Memo> memos, int page, int pages) {}
}
