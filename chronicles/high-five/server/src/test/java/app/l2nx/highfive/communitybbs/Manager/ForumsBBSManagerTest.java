/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communitybbs.Manager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.communitybbs.BB.Forum;
import app.l2nx.highfive.communitybbs.BB.Post;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.forum.ForumRepository;
import app.l2nx.highfive.repository.forum.PostRepository;
import app.l2nx.highfive.repository.forum.TopicRepository;
import app.l2nx.highfive.repository.forum.model.ForumPermission;
import app.l2nx.highfive.repository.forum.model.ForumRow;
import app.l2nx.highfive.repository.forum.model.ForumType;
import app.l2nx.highfive.repository.forum.model.PostRow;
import app.l2nx.highfive.repository.forum.model.TopicRow;
import app.l2nx.highfive.repository.forum.model.TopicType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ForumsBBSManagerTest {
    private static final UUID ACCOUNT_ID = EntityIds.next();
    private static final UUID AUTHOR_ID = EntityIds.next();
    private static final Instant NOW = Instant.parse("2027-01-15T08:00:00Z");

    private final ForumRepository forums = mock(ForumRepository.class);
    private final TopicRepository topics = mock(TopicRepository.class);
    private final PostRepository posts = mock(PostRepository.class);
    private final ForumsBBSManager manager = new ForumsBBSManager(
            forums,
            topics,
            posts,
            mock(JdbcAggregateOperations.class),
            mock(TransactionTemplate.class),
            mock(BackgroundQueries.class));

    @Nested
    class InitRoot {
        @Test
        void initRoot_shouldHoldTheWholeTree_whenForumsNestBelowTheRoot() {
            when(forums.findAll())
                    .thenReturn(List.of(
                            forum(3, 2, ForumType.MEMO, null).toBuilder()
                                    .accountId(ACCOUNT_ID)
                                    .build(),
                            forum(2, 1, ForumType.NORMAL, "Nested"),
                            forum(1, null, ForumType.ROOT, "NormalRoot")));
            when(topics.findAll())
                    .thenReturn(List.of(TopicRow.builder()
                            .id(10)
                            .forumId(3)
                            .characterId(AUTHOR_ID)
                            .title("Memo")
                            .topicType(TopicType.MEMO)
                            .createdAt(NOW)
                            .build()));
            when(posts.findAll()).thenReturn(List.of(post(22), post(20), post(21)));

            WorldLoopExtension.runInPass(manager::initRoot);

            final Post actual = WorldLoopExtension.callInPass(() -> {
                final Forum nested = manager.getForumByName("Nested");
                return nested.getChildByAccount(ACCOUNT_ID).getTopic(10).getPost();
            });
            assertThat(IntStream.range(0, 3)
                            .mapToObj(index -> actual.getCPost(index).getPostId()))
                    .containsExactly(20L, 21L, 22L);
        }
    }

    private static ForumRow forum(int id, Integer parentId, ForumType type, String name) {
        return ForumRow.builder()
                .id(id)
                .parentId(parentId)
                .name(name)
                .forumType(type)
                .permission(ForumPermission.ALL)
                .build();
    }

    private static PostRow post(long id) {
        return PostRow.builder()
                .id(id)
                .topicId(10)
                .characterId(AUTHOR_ID)
                .content("post " + id)
                .createdAt(NOW)
                .build();
    }
}
