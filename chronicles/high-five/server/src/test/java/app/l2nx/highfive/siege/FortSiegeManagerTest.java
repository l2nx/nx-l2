/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.FortSiegeAggregate;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.FortSiegeCourseRepository;
import app.l2nx.highfive.repository.siege.FortSiegeHeadquartersRepository;
import app.l2nx.highfive.repository.siege.FortSiegeRuinRepository;
import app.l2nx.highfive.siege.repository.FortSiegeClan;
import app.l2nx.highfive.siege.repository.FortSiegeClanRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FortSiegeManagerTest {
    private static final int FORT_ID = 101;
    private static final int CLAN_ID = 268_435_460;
    private static final int DISSOLVED_CLAN_ID = 268_435_461;

    private final FortSiegeClanRepository siegeClans = mock(FortSiegeClanRepository.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final FortSiegeManager manager = new FortSiegeManager(
            siegeClans,
            mock(FortSiegeCourseRepository.class),
            mock(FortSiegeRuinRepository.class),
            mock(FortSiegeHeadquartersRepository.class),
            mock(JdbcAggregateOperations.class));

    private MockedStatic<ClanTable> clanTable;

    @BeforeEach
    void bindClanTable() {
        clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
    }

    @AfterEach
    void releaseClanTable() {
        clanTable.close();
    }

    @Nested
    class CheckIsRegistered {
        @Test
        void checkIsRegistered_shouldAnswerFromMemory_whenTheClanRegistered() {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(CLAN_ID);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                manager.saveSiegeClan(FORT_ID, CLAN_ID);
                return manager.checkIsRegistered(clan, FORT_ID);
            });

            assertThat(actual).isTrue();
            verifyNoInteractions(siegeClans);
        }
    }

    @Nested
    class SaveSiegeClan {
        @Test
        void saveSiegeClan_shouldCommitWithTheMoveThatPaysForIt() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().join(EntityIds.next());
                    manager.saveSiegeClan(FORT_ID, CLAN_ID);
                });
                return WorldPartition.writeBehind().isLinked(AggregateIds.named(FortSiegeAggregate.TYPE, FORT_ID));
            });

            assertThat(actual).isTrue();
        }
    }

    @Nested
    class SiegeClanRows {
        @Test
        void siegeClanRows_shouldLeaveOutAClanNoLongerLoaded() {
            final UUID clanId = EntityIds.next();
            when(clans.findPersistentId(CLAN_ID)).thenReturn(Optional.of(clanId));
            when(clans.findPersistentId(DISSOLVED_CLAN_ID)).thenReturn(Optional.empty());

            final List<FortSiegeClan> actual = WorldLoopExtension.callInPass(() -> {
                manager.saveSiegeClan(FORT_ID, CLAN_ID);
                manager.saveSiegeClan(FORT_ID, DISSOLVED_CLAN_ID);
                return manager.siegeClanRows(FORT_ID);
            });

            assertThat(actual).containsExactly(new FortSiegeClan(new FortSiegeClan.Key(FORT_ID, clanId)));
        }
    }

    @Nested
    class GetSieges {
        @Test
        void getSieges_shouldReturnACopy_whenASiegeIsAddedAfterwards() {
            final FortSiege first = mock(FortSiege.class);

            final List<FortSiege> actual = WorldLoopExtension.callInPass(() -> {
                manager.addSiege(first);
                final List<FortSiege> sieges = manager.getSieges();
                manager.addSiege(mock(FortSiege.class));
                return sieges;
            });

            assertThat(actual).containsExactly(first);
        }

        @Test
        void getSieges_shouldBeReadOnly() {
            final FortSiege siege = mock(FortSiege.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager.getSieges().add(siege)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
