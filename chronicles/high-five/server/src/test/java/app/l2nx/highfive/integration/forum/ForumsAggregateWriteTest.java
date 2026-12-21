/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.forum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.communitybbs.BB.Forum;
import app.l2nx.highfive.communitybbs.Manager.ForumsAggregate;
import app.l2nx.highfive.communitybbs.Manager.ForumsBBSManager;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.forum.ForumRepository;
import app.l2nx.highfive.repository.forum.PostRepository;
import app.l2nx.highfive.repository.forum.TopicRepository;
import app.l2nx.highfive.repository.forum.model.PostRow;
import app.l2nx.highfive.repository.forum.model.TopicRow;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ForumsAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID FORUMS_ID = AggregateIds.named(ForumsAggregate.TYPE);

    private final ForumRepository forumRows = DATA.repository(ForumRepository.class);
    private final TopicRepository topicRows = DATA.repository(TopicRepository.class);
    private final PostRepository postRows = DATA.repository(PostRepository.class);
    private final ForumsBBSManager manager = new ForumsBBSManager(
            forumRows,
            topicRows,
            postRows,
            DATA.template(),
            TRANSACTIONS,
            new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)));
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private UUID author;
    private UUID clanId;
    private int memo;
    private int kept;
    private int dropped;

    @BeforeEach
    void storeBoard() {
        new IdManager(registry);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM forums WHERE parent_id IS NOT NULL").update();
        author = insertCharacter();
        clanId = insertClan();
        memo = JDBC.sql("""
            INSERT INTO forums (parent_id, forum_type, permission, account_id)
            SELECT id, 'MEMO', 'OWNERONLY', ? FROM forums WHERE name = 'MemoRoot'
            RETURNING id\
            """).param(EntityIds.next()).query(Integer.class).single();
        JDBC.sql("""
            INSERT INTO forums (parent_id, forum_type, permission, clan_id)
            SELECT id, 'CLAN', 'CLANMEMBERONLY', ? FROM forums WHERE name = 'ClanRoot'\
            """).param(clanId).update();
        kept = storedTopic("Kept", "first");
        dropped = storedTopic("Dropped", "gone");
        WorldLoopExtension.runInPass(manager::initRoot);
    }

    private int storedTopic(String title, String content) {
        final int topic = JDBC.sql("""
            INSERT INTO topics (forum_id, character_id, title, topic_type, created_at)
            VALUES (?, ?, ?, 'MEMO', ?)
            RETURNING id\
            """)
                .params(memo, author, title, JdbcTimes.utc(NOW))
                .query(Integer.class)
                .single();
        JDBC.sql("INSERT INTO posts (topic_id, character_id, content, created_at) VALUES (?, ?, ?, ?)")
                .params(topic, author, content, JdbcTimes.utc(NOW))
                .update();
        return topic;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(FORUMS_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        WorldLoopExtension.runInPass(() -> {
            assertThat(forumRows.findAll()).containsExactlyInAnyOrderElementsOf(manager.forumRows());
            assertThat(topicRows.findAll()).containsExactlyInAnyOrderElementsOf(manager.topicRows());
            assertThat(postRows.findAll()).containsExactlyInAnyOrderElementsOf(manager.postRows());
        });
    }

    private boolean hasUnsavedChanges() {
        return WorldLoopExtension.callInPass(() -> WorldPartition.writeBehind().hasUnsavedChanges(FORUMS_ID));
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteEveryTableAsMemoryHoldsIt() {
            WorldLoopExtension.runInPass(() -> {
                final Forum forum = manager.getForumByID(memo);
                forum.getTopic(kept).getPost().getCPost(0).setPostText("edited");
                forum.rmTopicByID(dropped);
                manager.createTopic(forum, "New", author, "hello", NOW, () -> {});
                manager.memoForum(EntityIds.next(), created -> {});
                manager.clanForum(insertClan(), created -> {});
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(Duration.ZERO);

            save();

            assertStoredAsMemoryHolds();
            assertThat(topicRows.findAll()).extracting(TopicRow::title).containsExactlyInAnyOrder("Kept", "New");
            assertThat(postRows.findAll()).extracting(PostRow::content).containsExactlyInAnyOrder("edited", "hello");
            assertThat(forumRows.findAll()).hasSize(4 + 4);
        }

        @Test
        void hasUnsavedChanges_shouldBeFalse_whenCreatedRowsAreStored() {
            WorldLoopExtension.runInPass(() -> {
                manager.createTopic(manager.getForumByID(memo), "New", author, "hello", NOW, () -> {});
                manager.memoForum(EntityIds.next(), created -> {});
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(hasUnsavedChanges()).isFalse();
            assertThat(topicRows.findAll()).hasSize(3);
            assertThat(postRows.findAll()).hasSize(3);
            assertThat(forumRows.findAll()).hasSize(4 + 3);
        }

        @Test
        void hasUnsavedChanges_shouldBeFalse_whenMemoryIsAsLoaded() {
            assertThat(hasUnsavedChanges()).isFalse();
        }
    }

    @Nested
    class OwnedForums {
        @Test
        void memoForum_shouldStoreOneForum_whenAskedAgainBeforeItIsStored() {
            final UUID account = EntityIds.next();
            final List<Forum> answered = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                manager.memoForum(account, answered::add);
                manager.memoForum(account, answered::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(answered)
                    .hasSize(2)
                    .allSatisfy(forum -> assertThat(forum).isSameAs(answered.get(0)));
            assertThat(JDBC.sql("SELECT count(*) FROM forums WHERE account_id = ?")
                            .param(account)
                            .query(Integer.class)
                            .single())
                    .isEqualTo(1);
        }

        @Test
        void clanForum_shouldAnswerTheStoredForum_whenTheClanHasOne() {
            final Forum actual = WorldLoopExtension.callInPass(() -> {
                final List<Forum> answered = new ArrayList<>();
                manager.clanForum(clanId, answered::add);
                return answered.get(0);
            });

            assertThat(actual.getID())
                    .isEqualTo(forumRows.findAll().stream()
                            .filter(row -> clanId.equals(row.clanId()))
                            .findFirst()
                            .orElseThrow()
                            .id());
        }
    }

    @Nested
    class Cascades {
        @Test
        void forgetCharacter_shouldDropTheRowsTheCharacterDeletionCascades() {
            final int handle = registry.handleOf(author);
            JDBC.sql("DELETE FROM characters WHERE id = ?").param(author).update();

            WorldLoopExtension.runInPass(() -> manager.forgetCharacter(handle, author));
            save();

            assertStoredAsMemoryHolds();
            assertThat(topicRows.findAll()).isEmpty();
        }

        @Test
        void releaseClan_shouldDropTheForumTheClanDeletionCascades() {
            JDBC.sql("DELETE FROM clans WHERE id = ?").param(clanId).update();

            WorldLoopExtension.runInPass(() -> manager.releaseClan(clanId));
            save();

            assertStoredAsMemoryHolds();
            assertThat(forumRows.findAll()).hasSize(4 + 1);
        }
    }
}
