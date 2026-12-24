/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeSidesTest {
    private static final int CASTLE = 3;
    private static final int FORT = 101;
    private static final int HALL = 21;

    private final Siege castleSiege = mock(Siege.class);
    private final Castle castle = mock(Castle.class);
    private final FortSiege fortSiege = mock(FortSiege.class);
    private final ClanHallSiege<?> hallSiege = mock(ClanHallSiege.class);
    private final TerritoryWarManager territories = mock(TerritoryWarManager.class);
    private final Clan clan = mock(Clan.class);
    private final Clan otherClan = mock(Clan.class);
    private final Player player = member(clan);
    private final Player other = member(otherClan);

    private static int fameAfterFiveMinutes(Player player) {
        WorldLoopExtension.passAfter(Duration.ofMinutes(5));
        return WorldLoopExtension.callInPass(() -> Fame.of(player));
    }

    private static Player member(Clan clan) {
        final Player member = mock(Player.class);
        when(member.getClan()).thenReturn(clan);
        when(member.changedState(any())).thenReturn(new ChangedState());
        WorldTestObjects.place(member);
        return member;
    }

    private final boolean fameEnabled = PlayerConfig.FAME_SYSTEM_ENABLED;
    private final int mostFame = PlayerConfig.MAX_PERSONAL_FAME_POINTS;

    @BeforeEach
    void setUp() {
        when(castleSiege.getCastle()).thenReturn(castle);
        when(castle.getOwner()).thenReturn(mock(Clan.class));
    }

    @AfterEach
    void tearDown() {
        PlayerConfig.FAME_SYSTEM_ENABLED = fameEnabled;
        PlayerConfig.MAX_PERSONAL_FAME_POINTS = mostFame;
        WorldLoopExtension.runInPass(() -> {
            SiegeSides.ended(CASTLE);
            SiegeSides.ended(FORT);
            SiegeSides.ended(HALL);
            SiegeSides.territoryWarEnded();
        });
    }

    @Test
    void shown_shouldStayTheSideAtTheCastle_whenTheSiegeOfAFortEndsFirst() {
        when(castleSiege.checkIsAttacker(clan)).thenReturn(true);
        when(fortSiege.checkIsDefender(clan)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(FORT, fortSiege);
            assertThat(SiegeSides.shown(player)).isEqualTo(SiegeSide.DEFENDER);
            SiegeSides.begun(CASTLE, castleSiege);
            assertThat(SiegeSides.shown(player)).isEqualTo(SiegeSide.ATTACKER);
            assertThat(SiegeSides.of(player, FORT)).isEqualTo(SiegeSide.DEFENDER);
            SiegeSides.ended(FORT);
            assertThat(SiegeSides.shown(player)).isEqualTo(SiegeSide.ATTACKER);
            assertThat(SiegeSides.of(player, FORT)).isNull();
            SiegeSides.ended(CASTLE);
            assertThat(SiegeSides.shown(player)).isNull();
        });
    }

    @Test
    void shown_shouldBeTheSideWhereThePlayerStands_beforeAnyOther() {
        when(castleSiege.checkIsAttacker(clan)).thenReturn(true);
        when(fortSiege.checkIsDefender(clan)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(CASTLE, castleSiege);
            SiegeSides.begun(FORT, fortSiege);
            SiegeSides.entered(player, FORT);
            assertThat(SiegeSides.shown(player)).isEqualTo(SiegeSide.DEFENDER);
            verify(player).updateUserInfo();
            SiegeSides.left(player, FORT);
            assertThat(SiegeSides.shown(player)).isEqualTo(SiegeSide.ATTACKER);
            verify(player, times(2)).updateUserInfo();
        });
    }

    @Test
    void entered_shouldTellNothing_whenTheSideStaysTheSame() {
        when(castleSiege.checkIsAttacker(clan)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(CASTLE, castleSiege);
            SiegeSides.entered(player, CASTLE);
            SiegeSides.left(player, CASTLE);
        });

        verify(player, never()).updateUserInfo();
    }

    @Test
    void takesPartHere_shouldFollowTheClan_whenThePlayerJoinsAndLeavesInsideTheZone() {
        when(hallSiege.checkIsAttacker(clan)).thenReturn(true);
        final Player newcomer = member(null);

        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(HALL, hallSiege);
            SiegeSides.entered(newcomer, HALL);
            assertThat(SiegeSides.takesPartHere(newcomer)).isFalse();
            when(newcomer.getClan()).thenReturn(clan);
            assertThat(SiegeSides.takesPartHere(newcomer)).isTrue();
            when(newcomer.getClan()).thenReturn(null);
            assertThat(SiegeSides.takesPartHere(newcomer)).isFalse();
        });
    }

    @Test
    void clanChanged_shouldBeginAndEndTheFame_ofWhoStandsInTheZone() {
        when(castleSiege.checkIsAttacker(clan)).thenReturn(true);
        when(castleSiege.giveFame()).thenReturn(true);
        when(castleSiege.getFameFrequency()).thenReturn(300);
        when(castleSiege.getFameAmount()).thenReturn(125);
        final Player newcomer = member(null);
        when(newcomer.getLevel()).thenReturn(40);
        when(newcomer.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        when(newcomer.getClient()).thenReturn(mock(GameClient.class));
        PlayerConfig.FAME_SYSTEM_ENABLED = true;
        PlayerConfig.MAX_PERSONAL_FAME_POINTS = 1_000;

        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(CASTLE, castleSiege);
            SiegeSides.entered(newcomer, CASTLE);
        });
        assertThat(fameAfterFiveMinutes(newcomer)).isZero();

        WorldLoopExtension.runInPass(() -> {
            when(newcomer.getClan()).thenReturn(clan);
            SiegeSides.clanChanged(newcomer);
        });
        assertThat(fameAfterFiveMinutes(newcomer)).isEqualTo(125);

        WorldLoopExtension.runInPass(() -> {
            when(newcomer.getClan()).thenReturn(null);
            SiegeSides.clanChanged(newcomer);
        });
        assertThat(fameAfterFiveMinutes(newcomer)).isEqualTo(125);
    }

    @Test
    void takesPartHere_shouldBeFalse_inTheZoneOfAnotherSiege() {
        when(castleSiege.checkIsAttacker(clan)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(CASTLE, castleSiege);
            SiegeSides.begun(FORT, fortSiege);
            SiegeSides.entered(player, FORT);
            assertThat(SiegeSides.takesPartHere(player)).isFalse();
            SiegeSides.entered(player, CASTLE);
            // The fort lets go of the player after the castle has taken it.
            SiegeSides.left(player, FORT);
            assertThat(SiegeSides.takesPartHere(player)).isTrue();
        });
    }

    @Test
    void of_shouldGoByTheTerritory_atEveryCastleAndFort_duringATerritoryWar() {
        when(territories.getRegisteredTerritoryId(player)).thenReturn(81);
        when(castleSiege.checkIsDefender(otherClan)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(CASTLE, castleSiege);
            SiegeSides.territoryWarBegun(territories);
            assertThat(SiegeSides.of(player, FORT)).isEqualTo(SiegeSide.TERRITORY_ATTACKER);
            assertThat(SiegeSides.shown(player)).isEqualTo(SiegeSide.TERRITORY_ATTACKER);
            assertThat(SiegeSides.of(other, CASTLE)).isNull();
            SiegeSides.territoryWarEnded();
            assertThat(SiegeSides.of(other, CASTLE)).isEqualTo(SiegeSide.DEFENDER);
        });
    }

    @Test
    void hall_shouldKeepItsOwnSiege_duringATerritoryWar() {
        attack(hallSiege);
        when(territories.getRegisteredTerritoryId(other)).thenReturn(81);

        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(HALL, hallSiege);
            SiegeSides.territoryWarBegun(territories);
            assertThat(SiegeSides.of(player, HALL)).isEqualTo(SiegeSide.ATTACKER);
            assertThat(SiegeSides.of(player, CASTLE)).isNull();
            assertThat(SiegeSides.shown(player)).isEqualTo(SiegeSide.ATTACKER);

            // In both: the war stands for the castles, which come first.
            assertThat(SiegeSides.of(other, HALL)).isEqualTo(SiegeSide.ATTACKER);
            assertThat(SiegeSides.shown(other)).isEqualTo(SiegeSide.TERRITORY_ATTACKER);

            SiegeSides.entered(player, HALL);
            SiegeSides.entered(other, HALL);
            assertThat(SiegeSides.takesPartHere(player)).isTrue();
            assertThat(SiegeSides.shown(other)).isEqualTo(SiegeSide.ATTACKER);
            assertThat(SiegeSides.areAllies(SiegeSides.around(player, other), player, other))
                    .isTrue();
        });
    }

    @Test
    void areAllies_shouldEndBetweenAttackers_whenTheCastleFalls() {
        attack(castleSiege);
        attack(fortSiege);

        WorldLoopExtension.runInPass(() -> {
            assertThat(SiegeSides.areAllies(castleSiege, player, other)).isTrue();
            when(castle.isFirstMidVictory()).thenReturn(true);
            assertThat(SiegeSides.areAllies(castleSiege, player, other)).isFalse();
            assertThat(SiegeSides.areAllies(fortSiege, player, other)).isTrue();
        });
    }

    @Test
    void areAllies_shouldBeFalse_betweenTheSidesAndForWhoTakesNoPart() {
        when(castleSiege.checkIsAttacker(clan)).thenReturn(true);
        final Player stranger = member(mock(Clan.class));

        WorldLoopExtension.runInPass(() -> {
            assertThat(SiegeSides.areAllies(castleSiege, player, other)).isFalse();
            when(castleSiege.checkIsDefender(otherClan)).thenReturn(true);
            assertThat(SiegeSides.areAllies(castleSiege, player, other)).isFalse();
            assertThat(SiegeSides.areAllies(castleSiege, stranger, stranger)).isFalse();
        });
    }

    private void attack(Siegable siege) {
        when(siege.checkIsAttacker(clan)).thenReturn(true);
        when(siege.checkIsAttacker(otherClan)).thenReturn(true);
    }
}
