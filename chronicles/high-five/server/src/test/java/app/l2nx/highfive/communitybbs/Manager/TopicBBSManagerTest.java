/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communitybbs.Manager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogWindows;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class TopicBBSManagerTest {
    private static final UUID OWNER_ACCOUNT_ID = EntityIds.next();
    private static final UUID AUTHOR_ID = EntityIds.next();
    private static final Instant NOW = Instant.parse("2027-01-15T08:00:00Z");
    private static final int MEMO_FORUM = 2;
    private static final int TOPIC = 10;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final ForumRepository forums = mock(ForumRepository.class);
    private final TopicRepository topics = mock(TopicRepository.class);
    private final PostRepository posts = mock(PostRepository.class);
    private final BackgroundQueries queries = mock(BackgroundQueries.class);
    private final ForumsBBSManager board = new ForumsBBSManager(
            forums, topics, posts, mock(JdbcAggregateOperations.class), mock(TransactionTemplate.class), queries);
    private final TopicBBSManager manager = new TopicBBSManager();

    @BeforeEach
    void loadBoard() {
        when(forums.findAll())
                .thenReturn(List.of(
                        ForumRow.builder()
                                .id(1)
                                .name("MemoRoot")
                                .forumType(ForumType.ROOT)
                                .permission(ForumPermission.ALL)
                                .build(),
                        ForumRow.builder()
                                .id(MEMO_FORUM)
                                .parentId(1)
                                .forumType(ForumType.MEMO)
                                .permission(ForumPermission.OWNERONLY)
                                .accountId(OWNER_ACCOUNT_ID)
                                .build()));
        when(topics.findAll())
                .thenReturn(List.of(TopicRow.builder()
                        .id(TOPIC)
                        .forumId(MEMO_FORUM)
                        .characterId(AUTHOR_ID)
                        .title("Memo")
                        .topicType(TopicType.MEMO)
                        .createdAt(NOW)
                        .build()));
        when(posts.findAll())
                .thenReturn(List.of(PostRow.builder()
                        .id(20L)
                        .topicId(TOPIC)
                        .characterId(AUTHOR_ID)
                        .content("memo text")
                        .createdAt(NOW)
                        .build()));
        WorldLoopExtension.runInPass(board::initRoot);
    }

    @Nested
    class Delete {
        @Test
        void parsecmd_shouldKeepTheTopic_whenTheForumIsAnotherAccountsMemo() {
            final Player stranger = player(EntityIds.next());

            WorldLoopExtension.runInPass(
                    () -> manager.parsecmd("_bbstopics;del;" + MEMO_FORUM + ";" + TOPIC, stranger));

            assertThat(memoTopicPresent()).isTrue();
        }

        @Test
        void parsecmd_shouldRemoveTheTopic_whenTheForumIsThePlayersMemo() {
            final Player owner = player(OWNER_ACCOUNT_ID);

            WorldLoopExtension.runInPass(() -> manager.parsecmd("_bbstopics;del;" + MEMO_FORUM + ";" + TOPIC, owner));

            assertThat(memoTopicPresent()).isFalse();
        }

        @Test
        void parsewrite_shouldKeepTheTopic_whenTheForumIsAnotherAccountsMemo() {
            final Player stranger = player(EntityIds.next());

            WorldLoopExtension.runInPass(() ->
                    manager.parsewrite("del", String.valueOf(MEMO_FORUM), String.valueOf(TOPIC), null, null, stranger));

            assertThat(memoTopicPresent()).isTrue();
        }
    }

    @Nested
    class Create {
        @Test
        void parsewrite_shouldStoreNoTopic_whenTheForumIsAnotherAccountsMemo() {
            final Player stranger = player(EntityIds.next());

            WorldLoopExtension.runInPass(
                    () -> manager.parsewrite("crea", String.valueOf(MEMO_FORUM), null, "planted", "Planted", stranger));

            verify(queries, never()).run(any(), any(), any(), any());
        }

        @Test
        void parsewrite_shouldStoreTheTopic_whenTheForumIsThePlayersMemo() {
            final Player owner = player(OWNER_ACCOUNT_ID);

            WorldLoopExtension.runInPass(
                    () -> manager.parsewrite("crea", String.valueOf(MEMO_FORUM), null, "note", "Note", owner));

            verify(queries).run(any(), any(), any(), any());
        }
    }

    private boolean memoTopicPresent() {
        return WorldLoopExtension.callInPass(
                () -> board.getForumByID(MEMO_FORUM).getTopic(TOPIC) != null);
    }

    private static Player player(UUID accountId) {
        final Player player = mock(Player.class);
        when(player.getAccountId()).thenReturn(accountId);
        when(player.getDialogs()).thenReturn(new DialogWindows());
        when(player.getCharacterId()).thenReturn(EntityIds.next());
        return player;
    }
}
