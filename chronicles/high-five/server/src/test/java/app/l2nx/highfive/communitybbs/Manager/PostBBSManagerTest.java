/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communitybbs.Manager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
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
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.transaction.support.TransactionTemplate;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PostBBSManagerTest {
    private static final UUID OWNER_ACCOUNT_ID = EntityIds.next();
    private static final UUID AUTHOR_ID = EntityIds.next();
    private static final Instant NOW = Instant.parse("2027-01-15T08:00:00Z");
    private static final int MEMO_FORUM = 2;
    private static final int TOPIC = 10;
    private static final String MEMO_TEXT = "memo text";
    private static final String MEMO_POST = MEMO_FORUM + ";" + TOPIC + ";0";

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final ForumRepository forums = mock(ForumRepository.class);
    private final TopicRepository topics = mock(TopicRepository.class);
    private final PostRepository posts = mock(PostRepository.class);
    private final ForumsBBSManager board = new ForumsBBSManager(
            forums,
            topics,
            posts,
            mock(JdbcAggregateOperations.class),
            mock(TransactionTemplate.class),
            mock(BackgroundQueries.class));
    private final PostBBSManager manager = new PostBBSManager();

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
                        .content(MEMO_TEXT)
                        .createdAt(NOW)
                        .build()));
        WorldLoopExtension.runInPass(board::initRoot);
    }

    @Nested
    class Edit {
        @Test
        void parsewrite_shouldKeepTheText_whenTheForumIsAnotherAccountsMemo() {
            final Player stranger = player(EntityIds.next());

            WorldLoopExtension.runInPass(
                    () -> manager.parsewrite(MEMO_POST, "_", "Content", "planted", "Content", stranger));

            assertThat(memoText()).isEqualTo(MEMO_TEXT);
        }

        @Test
        void parsewrite_shouldStoreTheText_whenTheForumIsThePlayersMemo() {
            final Player owner = player(OWNER_ACCOUNT_ID);

            // The edit shows the post again, and the post names its author.
            try (MockedStatic<IdManager> ids = mockStatic(IdManager.class);
                    MockedStatic<CharInfoTable> names = mockStatic(CharInfoTable.class)) {
                ids.when(IdManager::getInstance).thenReturn(mock(IdManager.class));
                names.when(CharInfoTable::getInstance).thenReturn(mock(CharInfoTable.class));

                WorldLoopExtension.runInPass(
                        () -> manager.parsewrite(MEMO_POST, "_", "Content", "edited", "Content", owner));
            }

            assertThat(memoText()).isEqualTo("edited");
        }
    }

    @Nested
    class Read {
        @Test
        void parsecmd_shouldNotShowTheText_whenTheForumIsAnotherAccountsMemo() {
            final Player stranger = player(EntityIds.next());

            WorldLoopExtension.runInPass(
                    () -> manager.parsecmd("_bbsposts;read;" + MEMO_FORUM + ";" + TOPIC, stranger));

            final ArgumentCaptor<ServerPacket> sent = ArgumentCaptor.forClass(ServerPacket.class);
            verify(stranger, atLeastOnce()).sendPacket(sent.capture());
            assertThat(sent.getAllValues())
                    .extracting("content", String.class)
                    .noneMatch(content -> content.contains(MEMO_TEXT));
        }
    }

    private String memoText() {
        return WorldLoopExtension.callInPass(() -> board.getForumByID(MEMO_FORUM)
                .getTopic(TOPIC)
                .getPost()
                .getCPost(0)
                .getPostText());
    }

    private static Player player(UUID accountId) {
        final Player player = mock(Player.class);
        when(player.getAccountId()).thenReturn(accountId);
        when(player.getDialogs()).thenReturn(new DialogWindows());
        return player;
    }
}
