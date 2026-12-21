/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.sql.AnnouncementsAggregate;
import app.l2nx.highfive.data.sql.AnnouncementsTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mechanics.announce.Announcement;
import app.l2nx.highfive.mechanics.announce.AnnouncementType;
import app.l2nx.highfive.mechanics.announce.AutoAnnouncement;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.world.AnnouncementRepository;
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
class AnnouncementsAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID ANNOUNCEMENTS_ID = AggregateIds.named(AnnouncementsAggregate.TYPE);

    private final AnnouncementRepository announcementRows = DATA.repository(AnnouncementRepository.class);
    private final AnnouncementsTable table = new AnnouncementsTable(
            announcementRows, DATA.template(), new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)));
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private int plain;
    private int scheduled;

    @BeforeEach
    void storeAnnouncements() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM announcements").update();
        plain = JDBC.sql("""
            INSERT INTO announcements (announcement_type, author, content) VALUES ('NORMAL', 'GM', 'Welcome')
            RETURNING id\
            """).query(Integer.class).single();
        scheduled = JDBC.sql("""
            INSERT INTO announcements (announcement_type, initial_delay_ms, interval_ms, author, content)
            VALUES ('AUTO_CRITICAL', 0, 60000, 'GM', 'Siege tonight')
            RETURNING id\
            """).query(Integer.class).single();
        JDBC.sql("INSERT INTO announcements (announcement_type, author, content) VALUES ('EVENT', 'GM', 'Event')")
                .update();
        WorldLoopExtension.runInPass(table::load);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(ANNOUNCEMENTS_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteTheTableAsMemoryHoldsIt() {
            final List<Boolean> stored = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                table.getAnnounce(plain).setContent("Welcome back");
                final AutoAnnouncement edited = (AutoAnnouncement) table.getAnnounce(scheduled);
                edited.setRepeat(3);
                edited.setDelay(120_000);
                table.storeAnnouncement(
                        new AutoAnnouncement(AnnouncementType.AUTO_NORMAL, "Vote", "GM", 0, 30_000, -1), stored::add);
                table.storeAnnouncement(new Announcement(AnnouncementType.CRITICAL, "Restart", "GM"), stored::add);
            });
            WorldLoopExtension.runInPass(() -> table.deleteAnnouncement(plain));

            save();

            assertThat(stored).containsExactly(true, true);
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            WorldLoopExtension.runInPass(() -> assertThat(announcementRows.findAll())
                    .hasSize(4)
                    .containsExactlyInAnyOrderElementsOf(table.rows()));
        }

        @Test
        void hasUnsavedChanges_shouldBeFalse_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(ANNOUNCEMENTS_ID));

            assertThat(actual).isFalse();
        }
    }
}
