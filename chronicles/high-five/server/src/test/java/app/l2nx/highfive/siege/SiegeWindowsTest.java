/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.FortSpawnHolder;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.siege.view.FortressSiegeShown;
import app.l2nx.highfive.siege.view.SiegeAttackersShown;
import app.l2nx.highfive.siege.view.SiegeClanView;
import app.l2nx.highfive.siege.view.SiegeDefendersShown;
import app.l2nx.highfive.siege.view.SiegeShown;
import java.time.Instant;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("FeatureConfig")
class SiegeWindowsTest {
    private static final int FORTRESS = 101;
    private static final int GIRAN = 3;
    private static final int OWNER = 7;
    private static final int DISSOLVED = 9;

    /** A big fortress counts its control room as taken from the beginning. */
    @ParameterizedTest(name = "{0} commanders, {1} alive: {2} barracks taken")
    @CsvSource({"3, 3, 0", "3, 1, 2", "3, 0, 3", "4, 4, 1", "4, 0, 5", "0, 0,"})
    void of_shouldCountTheBarracksOfAFortress_whoseCommandersAreDead(int commanders, int alive, Integer taken) {
        final FortSiege siege = mock(FortSiege.class);
        when(siege.getCommanderCount()).thenReturn(alive);
        final Fort fortress = mock(Fort.class);
        when(fortress.getResidenceId()).thenReturn(FORTRESS);
        when(fortress.getFortSize()).thenReturn(5);
        when(fortress.getSiege()).thenReturn(siege);
        final FortSiegeManager sieges = mock(FortSiegeManager.class);
        when(sieges.getCommanderSpawnList(FORTRESS))
                .thenReturn(Collections.nCopies(commanders, mock(FortSpawnHolder.class)));

        try (MockedStatic<FortSiegeManager> managers = mockStatic(FortSiegeManager.class)) {
            managers.when(FortSiegeManager::getInstance).thenReturn(sieges);
            assertThat(SiegeWindows.of(fortress)).isEqualTo(new FortressSiegeShown(FORTRESS, 5, taken));
        }
    }

    @Nested
    class CastleWindow {
        private final List<Integer> hours = FeatureConfig.SIEGE_HOUR_LIST;
        private final Castle castle = mock(Castle.class);
        private final Player viewer = mock(Player.class);

        @BeforeEach
        void aSiegeOnSunday() {
            FeatureConfig.SIEGE_HOUR_LIST = List.of(16, 20);
            final Calendar date = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            date.setTimeInMillis(Instant.parse("2026-12-27T18:45:31.5Z").toEpochMilli());
            when(castle.getResidenceId()).thenReturn(GIRAN);
            when(castle.getOwnerId()).thenReturn(OWNER);
            when(castle.getSiegeDate()).thenReturn(date);
        }

        @AfterEach
        void restore() {
            FeatureConfig.SIEGE_HOUR_LIST = hours;
        }

        /** The lord chooses the hour while there is time for it; everybody else reads the date. */
        @ParameterizedTest(name = "clan {0}, its leader: {1}, the time is over: {2}: lord {3}, chooses {4}")
        @CsvSource({
            "7, true, false, true, true",
            "7, true, true, true, false",
            "7, false, false, false, false",
            "8, true, false, false, false"
        })
        void of_shouldOfferTheHours_onlyToTheLordInTime(
                int clan, boolean leader, boolean over, boolean lord, boolean chooses) {
            when(viewer.getClanId()).thenReturn(clan);
            when(viewer.isClanLeader()).thenReturn(leader);
            when(castle.isTimeRegistrationOver()).thenReturn(over);

            final SiegeShown window = withClans(() -> SiegeWindows.of(castle, viewer));

            assertThat(window.lord()).isEqualTo(lord);
            assertThat(window.date()).isEqualTo(chooses ? null : Instant.parse("2026-12-27T18:45:31.5Z"));
            assertThat(window.choices())
                    .isEqualTo(
                            chooses
                                    ? List.of(
                                            Instant.parse("2026-12-27T16:00:00Z"),
                                            Instant.parse("2026-12-27T20:00:00Z"))
                                    : List.of());
            assertThat(window.owner().clanId()).isEqualTo(OWNER);
        }

        @Test
        void of_shouldShowNoOwner_forACastleWithoutOne() {
            when(castle.getOwnerId()).thenReturn(0);

            final SiegeShown window = withClans(() -> SiegeWindows.of(castle, viewer));

            assertThat(window.owner()).isNull();
            assertThat(window.lord()).isFalse();
        }

        @Test
        void attackers_shouldLeaveOutAClanThatIsNoMore() {
            final SiegeAttackersShown window = withClans(() -> SiegeWindows.attackers(
                    GIRAN,
                    List.of(
                            new SiegeClan(OWNER, SiegeClanType.ATTACKER),
                            new SiegeClan(DISSOLVED, SiegeClanType.ATTACKER),
                            new SiegeClan(8, SiegeClanType.ATTACKER))));

            assertThat(window.clans()).extracting(SiegeClanView::clanId).containsExactly(OWNER, 8);
        }

        /** First who defends already, then who only asks to. */
        @Test
        void defenders_shouldNameTheSideOfEach() {
            final Siege siege = mock(Siege.class);
            when(castle.getSiege()).thenReturn(siege);
            doReturn(List.of(
                            new SiegeClan(OWNER, SiegeClanType.OWNER),
                            new SiegeClan(DISSOLVED, SiegeClanType.DEFENDER)))
                    .when(siege)
                    .getDefenderClans();
            doReturn(List.of(new SiegeClan(8, SiegeClanType.DEFENDER_PENDING)))
                    .when(siege)
                    .getDefenderWaitingClans();

            final SiegeDefendersShown window = withClans(() -> SiegeWindows.defenders(castle));

            assertThat(window.clans())
                    .extracting(defender -> defender.clan().clanId(), SiegeDefendersShown.Defender::standing)
                    .containsExactly(tuple(OWNER, SiegeClanType.OWNER), tuple(8, SiegeClanType.DEFENDER_PENDING));
        }

        private <T> T withClans(Supplier<T> window) {
            final ClanTable table = mock(ClanTable.class);
            for (int id : new int[] {OWNER, 8}) {
                final Clan clan = mock(Clan.class);
                when(clan.getId()).thenReturn(id);
                when(table.getClan(id)).thenReturn(clan);
            }
            try (MockedStatic<ClanTable> clans = mockStatic(ClanTable.class)) {
                clans.when(ClanTable::getInstance).thenReturn(table);
                return WorldLoopExtension.callInPass(window);
            }
        }
    }
}
