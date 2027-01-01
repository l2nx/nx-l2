/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.boot.settings.Setting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.siege.CastleSiegeHeadquartersRepository;
import app.l2nx.highfive.repository.siege.CastleSiegeRepository;
import app.l2nx.highfive.repository.siege.CastleSiegeRuinRepository;
import app.l2nx.highfive.siege.repository.CastleSiegeClan;
import app.l2nx.highfive.siege.repository.CastleSiegeClanRepository;
import app.l2nx.highfive.siege.repository.CastleTrapUpgradeRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SIEGE")
@ResourceLock("GameSettings.FORT_SIEGE")
@ResourceLock("GameSettings.CLAN_HALL_SIEGE")
class SiegeManagerTest {
    private static final int CASTLE_ID = 3;
    private static final int OTHER_CASTLE_ID = 4;
    private static final int OWNER_CLAN_ID = 268_435_460;
    private static final int ATTACKER_CLAN_ID = 268_435_461;

    private final CastleSiegeClanRepository siegeClans = mock(CastleSiegeClanRepository.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final SiegeManager manager = newManager();

    private MockedStatic<ClanTable> clanTable;

    private SiegeManager newManager() {
        return new SiegeManager(
                siegeClans,
                mock(CastleTrapUpgradeRepository.class),
                mock(CastleSiegeRepository.class),
                mock(CastleSiegeRuinRepository.class),
                mock(CastleSiegeHeadquartersRepository.class),
                mock(JdbcAggregateOperations.class));
    }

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
    class HasSiegeSkills {
        @ParameterizedTest(name = "level {0}: {1}")
        @CsvSource({"3, false", "4, true", "5, true"})
        void hasSiegeSkills_shouldBeginAtTheLevelForAFortress_asShipped(int level, boolean expected) {
            assertThat(hasSiegeSkills(manager, level)).isEqualTo(expected);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("settings")
        void hasSiegeSkills_shouldBeginAtTheLowestLevel_whicheverSiegeItIsFor(Setting<?> setting) {
            try (ChangedSetting<?> _ = ChangedSetting.of(setting, "min-clan-level=2")) {
                final SiegeManager configured = newManager();

                assertThat(hasSiegeSkills(configured, 1)).isFalse();
                assertThat(hasSiegeSkills(configured, 2)).isTrue();
            }
        }

        static Stream<Named<Setting<?>>> settings() {
            return Stream.of(
                    Named.of("castle", GameSettings.SIEGE),
                    Named.of("fortress", GameSettings.FORT_SIEGE),
                    Named.of("clan hall", GameSettings.CLAN_HALL_SIEGE));
        }

        private static boolean hasSiegeSkills(SiegeManager manager, int level) {
            final Clan clan = mock(Clan.class);
            when(clan.getLevel()).thenReturn(level);
            return WorldLoopExtension.callInPass(() -> manager.hasSiegeSkills(clan));
        }
    }

    @Nested
    class CheckIsRegistered {
        @Test
        void checkIsRegistered_shouldAnswerFromMemory_whenTheClanRegistered() {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(ATTACKER_CLAN_ID);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                manager.saveSiegeClan(CASTLE_ID, ATTACKER_CLAN_ID, SiegeClanType.ATTACKER);
                return manager.checkIsRegistered(clan, CASTLE_ID);
            });

            assertThat(actual).isTrue();
            verifyNoInteractions(siegeClans);
        }
    }

    @Nested
    class DeleteSiegeClans {
        @Test
        void deleteSiegeClans_shouldDropOwnerRegistrationsAtEveryCastle_whenCastleHasOwner() {
            final List<Map<Integer, SiegeClanType>> actual = WorldLoopExtension.callInPass(() -> {
                manager.saveSiegeClan(CASTLE_ID, ATTACKER_CLAN_ID, SiegeClanType.ATTACKER);
                manager.saveSiegeClan(OTHER_CASTLE_ID, OWNER_CLAN_ID, SiegeClanType.ATTACKER);
                manager.saveSiegeClan(OTHER_CASTLE_ID, ATTACKER_CLAN_ID, SiegeClanType.DEFENDER_PENDING);
                manager.deleteSiegeClans(CASTLE_ID, OWNER_CLAN_ID);
                return List.of(manager.getSiegeClans(CASTLE_ID), manager.getSiegeClans(OTHER_CASTLE_ID));
            });

            assertThat(actual).containsExactly(Map.of(), Map.of(ATTACKER_CLAN_ID, SiegeClanType.DEFENDER_PENDING));
        }

        @Test
        void deleteSiegeClans_shouldKeepOtherCastlesRegistrations_whenCastleHasNoOwner() {
            final Map<Integer, SiegeClanType> actual = WorldLoopExtension.callInPass(() -> {
                manager.saveSiegeClan(OTHER_CASTLE_ID, OWNER_CLAN_ID, SiegeClanType.ATTACKER);
                manager.deleteSiegeClans(CASTLE_ID, 0);
                return manager.getSiegeClans(OTHER_CASTLE_ID);
            });

            assertThat(actual).containsExactly(Map.entry(OWNER_CLAN_ID, SiegeClanType.ATTACKER));
        }
    }

    @Nested
    class SiegeClanRows {
        @Test
        void siegeClanRows_shouldLeaveOutAClanNoLongerLoaded() {
            final UUID attackerId = EntityIds.next();
            when(clans.findPersistentId(ATTACKER_CLAN_ID)).thenReturn(Optional.of(attackerId));
            when(clans.findPersistentId(OWNER_CLAN_ID)).thenReturn(Optional.empty());

            final List<CastleSiegeClan> actual = WorldLoopExtension.callInPass(() -> {
                manager.saveSiegeClan(CASTLE_ID, ATTACKER_CLAN_ID, SiegeClanType.ATTACKER);
                manager.saveSiegeClan(CASTLE_ID, OWNER_CLAN_ID, SiegeClanType.DEFENDER);
                return manager.siegeClanRows(CASTLE_ID);
            });

            assertThat(actual)
                    .containsExactly(CastleSiegeClan.builder()
                            .id(new CastleSiegeClan.Key(CASTLE_ID, attackerId))
                            .side(SiegeClanType.ATTACKER)
                            .build());
        }
    }
}
