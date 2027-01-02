/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class TerritoryWarsTest {
    private final TerritoryWarManager manager = mock(TerritoryWarManager.class);
    private final CastleManager castles = mock(CastleManager.class);
    private final Player player = mock(Player.class);
    private final TerritoryWars wars = new TerritoryWars(manager);

    @Test
    void rewardOf_shouldNameTheCastleAndTheBadges() {
        final Castle giran = mock(Castle.class);
        when(giran.getName()).thenReturn("Giran");
        when(castles.getCastleById(3)).thenReturn(giran);
        when(manager.calcReward(player)).thenReturn(new int[] {83, 12});

        try (MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class)) {
            castleManager.when(CastleManager::getInstance).thenReturn(castles);

            assertThat(wars.rewardOf(player)).isEqualTo(new WarReward(3, "Giran", 12));
        }
    }

    @Test
    void rewardOf_shouldBeNull_forWhoFoughtForNobody() {
        when(manager.calcReward(player)).thenReturn(new int[] {0, 0});

        assertThat(wars.rewardOf(player)).isNull();
    }

    @Test
    void breakCatapult_shouldOpenTheCastleOfTheTerritory() {
        wars.breakCatapult(83);

        verify(manager).territoryCatapultDestroyed(3);
    }

    @Nested
    class Victors {
        private static final int OWN = 81;
        private static final int BEATEN = 82;
        private static final int NOBODY = 0;

        private final Servitor servitor = mock(Servitor.class);

        @BeforeEach
        void fight() {
            fightsFor(player, OWN);
            when(servitor.controller()).thenReturn(player);
        }

        private void fightsFor(Player fighter, int territory) {
            when(fighter.controller()).thenReturn(fighter);
            when(manager.getRegisteredTerritoryId(fighter)).thenReturn(territory);
        }

        private Player comrade(int territory, int x) {
            final Player comrade = mock(Player.class);
            fightsFor(comrade, territory);
            when(comrade.getX()).thenReturn(x);
            return comrade;
        }

        private void isInAPartyWith(Player... comrades) {
            final Party party = mock(Party.class);
            final List<Player> members = new ArrayList<>(List.of(player));
            members.addAll(List.of(comrades));
            when(party.getMembers()).thenReturn(members);
            when(player.getParty()).thenReturn(party);
        }

        private Creature killer(boolean servitorStruck) {
            return servitorStruck ? servitor : player;
        }

        @ParameterizedTest(name = "by the servitor: {0}")
        @ValueSource(booleans = {true, false})
        void victors_shouldBeThePlayerAlone_howeverFarTheServitorIs(boolean byTheServitor) {
            when(servitor.getX()).thenReturn(50_000);

            assertThat(wars.victors(killer(byTheServitor), BEATEN)).containsExactly(player);
        }

        @ParameterizedTest
        @ValueSource(ints = {BEATEN, NOBODY})
        void victors_shouldBeNobody_whenThePlayerIsOfTheBeatenSideOrOfNone(int side) {
            fightsFor(player, side);

            assertThat(wars.victors(player, BEATEN)).isEmpty();
        }

        @Test
        void victors_shouldBeThoseOfTheParty_whoFightForAnotherTerritory() {
            fightsFor(player, NOBODY);
            final Player comrade = comrade(OWN, 0);
            final Player ofAThirdTerritory = comrade(83, 0);
            isInAPartyWith(comrade, comrade(BEATEN, 0), comrade(NOBODY, 0), ofAThirdTerritory);

            assertThat(wars.victors(player, BEATEN)).containsExactly(comrade, ofAThirdTerritory);
        }

        @ParameterizedTest(name = "{1} from the killer, the servitor: {0}")
        @CsvSource({"false, 2000, true", "false, 2001, false", "true, 2000, true", "true, 2001, false"})
        void victors_shouldBeWithin2000OfWhoHasStruck(boolean byTheServitor, int distance, boolean counts) {
            final Creature killer = killer(byTheServitor);
            when(killer.getX()).thenReturn(50_000);
            final Player comrade = comrade(OWN, 50_000 + distance);
            isInAPartyWith(comrade);

            assertThat(wars.victors(killer, BEATEN).contains(comrade)).isEqualTo(counts);
        }

        @Test
        void victors_shouldMeasureAlongTheGround() {
            final Player onATower = comrade(OWN, 0);
            when(onATower.getZ()).thenReturn(5_000);
            isInAPartyWith(onATower);

            assertThat(wars.victors(player, BEATEN)).containsExactly(player, onATower);
        }

        @Test
        void victors_shouldLeaveOutWhoIsInAnotherInstance() {
            final Player away = comrade(OWN, 0);
            when(away.getInstanceId()).thenReturn(7);
            isInAPartyWith(away);

            assertThat(wars.victors(player, BEATEN)).containsExactly(player);
        }
    }
}
