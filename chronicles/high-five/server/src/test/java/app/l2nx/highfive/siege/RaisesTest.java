/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RaisesTest {
    private static final int RESIDENCE = 3;
    private static final int RESURRECTION = 1_016;
    private static final int BATTLEGROUND_SCROLL = 2_393;
    private static final MessageKey NO_BASE_CAMP =
            MessageKey.IF_A_BASE_CAMP_DOES_NOT_EXIST_RESURRECTION_IS_NOT_POSSIBLE;
    private static final MessageKey TOWER_DESTROYED =
            MessageKey.THE_GUARDIAN_TOWER_HAS_BEEN_DESTROYED_AND_RESURRECTION_IS_NOT_POSSIBLE;
    private static final MessageKey NOT_ON_A_BATTLEFIELD =
            MessageKey.IT_IS_NOT_POSSIBLE_TO_RESURRECT_IN_BATTLEFIELDS_WHERE_A_SIEGE_WAR_IS_TAKING_PLACE;

    private final Player player = WorldTestObjects.player(1);
    private final Clan clan = mock(Clan.class);
    private final Skill skill = mock(Skill.class);
    private boolean headquarters;

    @BeforeEach
    void aDeadPlayerOnTheBattlefield() {
        when(player.asPlayer()).thenReturn(player);
        when(player.getClan()).thenReturn(clan);
        when(player.isInsideZone(ZoneId.SIEGE)).thenReturn(true);
        when(skill.getId()).thenReturn(RESURRECTION);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> {
            SiegeSides.ended(RESIDENCE);
            SiegeSides.territoryWarEnded();
        });
    }

    @Test
    void refusal_shouldBeNone_outsideABattlefield() {
        when(player.isInsideZone(ZoneId.SIEGE)).thenReturn(false);

        assertThat(refusalOf(player)).isNull();
    }

    @ParameterizedTest
    @ValueSource(classes = {Siege.class, FortSiege.class, ClanHallSiege.class})
    void attacker_shouldNeedHeadquarters_inEverySiege(Class<? extends Siegable> kind) {
        final Siegable siege = mock(kind);
        when(siege.checkIsAttacker(clan)).thenReturn(true);
        begun(siege);

        assertThat(refusalOf(player)).isEqualTo(NO_BASE_CAMP);
        headquarters = true;
        assertThat(refusalOf(player)).isNull();
    }

    @Test
    void fighterOfATerritoryWar_shouldNeedHeadquarters() {
        final TerritoryWarManager war = mock(TerritoryWarManager.class);
        when(war.getRegisteredTerritoryId(player)).thenReturn(81);
        WorldLoopExtension.runInPass(() -> {
            SiegeSides.territoryWarBegun(war);
            SiegeSides.entered(player, RESIDENCE);
        });

        assertThat(refusalOf(player)).isEqualTo(NO_BASE_CAMP);
        headquarters = true;
        assertThat(refusalOf(player)).isNull();
    }

    @ParameterizedTest
    @CsvSource({"3, true", "2, true", "1, false", "0, false"})
    void defenderOfACastle_shouldNeedTwoTowers(int towers, boolean raised) {
        final Siege siege = mock(Siege.class);
        when(siege.checkIsDefender(clan)).thenReturn(true);
        when(siege.getControlTowerCount()).thenReturn(towers);
        begun(siege);

        assertThat(refusalOf(player)).isEqualTo(raised ? null : TOWER_DESTROYED);
    }

    @Test
    void defenderOfAFortress_shouldNotBeRaised() {
        final FortSiege siege = mock(FortSiege.class);
        when(siege.checkIsDefender(clan)).thenReturn(true);
        begun(siege);

        assertThat(refusalOf(player)).isEqualTo(NOT_ON_A_BATTLEFIELD);
    }

    @Test
    void battlegroundScroll_shouldRaiseWhoTakesPart_andNobodyElse() {
        when(skill.getId()).thenReturn(BATTLEGROUND_SCROLL);
        final Siege siege = mock(Siege.class);
        begun(siege);

        assertThat(refusalOf(player)).isEqualTo(NOT_ON_A_BATTLEFIELD);
        when(siege.checkIsDefender(clan)).thenReturn(true);
        assertThat(refusalOf(player)).isNull();
    }

    @Test
    void pet_shouldBeRaisedAsItsOwner() {
        final Pet pet = mock(Pet.class);
        when(pet.asPlayer()).thenReturn(player);
        when(pet.isInsideZone(ZoneId.SIEGE)).thenReturn(true);
        final Siege siege = mock(Siege.class);
        begun(siege);

        assertThat(refusalOf(pet)).isEqualTo(NOT_ON_A_BATTLEFIELD);
        when(siege.checkIsAttacker(clan)).thenReturn(true);
        headquarters = true;
        assertThat(refusalOf(pet)).isNull();
    }

    private void begun(Siegable siege) {
        WorldLoopExtension.runInPass(() -> {
            SiegeSides.begun(RESIDENCE, siege);
            SiegeSides.entered(player, RESIDENCE);
        });
    }

    private MessageKey refusalOf(Playable dead) {
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<RestartPoints> points = mockStatic(RestartPoints.class)) {
                points.when(() -> RestartPoints.hasHeadquarters(player)).thenReturn(headquarters);
                return Raises.refusal(dead, skill);
            }
        });
    }
}
