/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clan.CrestPictures;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.Crest;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.crest.CrestRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrestTableTest {
    private static final int CREST = 5;
    private static final int OTHER_CREST = 6;

    private final CrestRepository repository = mock(CrestRepository.class);
    // Database work waits here until the test runs it, as the task executor would off the loop.
    private final List<Runnable> offLoop = new ArrayList<>();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final CrestTable table = new CrestTable(repository, new BackgroundQueries(offLoop::add, scheduler));
    private final ClanTable clans = mock(ClanTable.class);
    private final Clan clan = mock(Clan.class);
    private MockedStatic<ClanTable> clanTable;

    @BeforeEach
    void bindClans() {
        clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
        when(clans.getClans()).thenReturn(List.of(clan));
        when(clans.getClan(1)).thenReturn(clan);
        when(clan.getId()).thenReturn(1);
        when(clan.getCrestId()).thenReturn(CREST);
    }

    @AfterEach
    void releaseClans() {
        clanTable.close();
    }

    private static Crest crest(int id) {
        return new Crest(id, CrestPictures.of(CrestType.PLEDGE), CrestType.PLEDGE);
    }

    private void runOffLoop(int task) {
        offLoop.remove(task).run();
    }

    @Nested
    class Load {
        @Test
        void load_shouldDropTheCrestOfAClan_whenTheDatabaseHasItNoMore() {
            when(repository.findAll()).thenReturn(List.of());

            WorldLoopExtension.runInPass(table::load);

            verify(clan).setCrestId(0);
            verify(clan).changeClanCrest(0);
        }

        @Test
        void load_shouldDropTheCrestOfAClan_whenItIsNoPicture() {
            when(repository.findAll()).thenReturn(List.of(new Crest(CREST, new byte[] {1}, CrestType.PLEDGE)));

            WorldLoopExtension.runInPass(table::load);
            runOffLoop(0);

            verify(clan).changeClanCrest(0);
            verify(repository).delete(CREST);
        }

        @Test
        void load_shouldKeepTheCrestsOfClans_andDeleteTheOthers() {
            when(repository.findAll()).thenReturn(List.of(crest(CREST), crest(OTHER_CREST)));

            WorldLoopExtension.runInPass(table::load);
            runOffLoop(0);

            assertThat(WorldLoopExtension.callInPass(() -> table.getCrest(CREST)))
                    .isNotNull();
            assertThat(WorldLoopExtension.callInPass(() -> table.getCrest(OTHER_CREST)))
                    .isNull();
            verify(clan, never()).setCrestId(anyInt());
            verify(repository, never()).delete(CREST);
            verify(repository).delete(OTHER_CREST);
        }
    }

    @Nested
    class CreateCrest {
        @Test
        void createCrest_shouldHandOverTheCrest_onceItIsStoredOffTheLoop() {
            when(repository.create(any(), eq(CrestType.PLEDGE))).thenReturn(crest(OTHER_CREST));
            final List<Crest> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(
                    () -> table.createCrest(clan, CrestPictures.of(CrestType.PLEDGE), CrestType.PLEDGE, actual::add));
            assertThat(actual).as("before the row is stored").isEmpty();
            runOffLoop(0);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(actual).extracting(Crest::getId).containsExactly(OTHER_CREST);
            assertThat(WorldLoopExtension.callInPass(() -> table.getCrest(OTHER_CREST)))
                    .isSameAs(actual.getFirst());
        }
    }

    @Test
    void createCrest_shouldStoreNothing_whenItIsNoPicture() {
        final boolean actual =
                WorldLoopExtension.callInPass(() -> table.createCrest(clan, new byte[] {1}, CrestType.PLEDGE, _ -> {}));

        assertThat(actual).isFalse();
        assertThat(offLoop).isEmpty();
    }

    @Nested
    class RemoveCrest {
        @Test
        void removeCrest_shouldDeleteTheRowAgain_untilTheDeleteCommits() {
            // A retry is handed to the executor as soon as it is scheduled.
            when(scheduler.getClock()).thenReturn(Clock.systemUTC());
            when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
                offLoop.add(call.getArgument(0));
                return null;
            });
            doThrow(new DataAccessResourceFailureException("database down"))
                    .doNothing()
                    .when(repository)
                    .delete(CREST);

            WorldLoopExtension.runInPass(() -> table.removeCrest(CREST));
            while (!offLoop.isEmpty()) {
                runOffLoop(0);
            }

            verify(repository, times(2)).delete(CREST);
        }
    }
}
