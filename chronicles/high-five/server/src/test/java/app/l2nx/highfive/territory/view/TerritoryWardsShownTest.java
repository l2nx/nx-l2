/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import app.l2nx.highfive.territory.view.TerritoryWardsShown.Ward;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class TerritoryWardsShownTest {
    private final TerritoryWarManager war = mock(TerritoryWarManager.class);

    private List<Ward> shown() {
        try (MockedStatic<TerritoryWarManager> wars = mockStatic(TerritoryWarManager.class)) {
            wars.when(TerritoryWarManager::getInstance).thenReturn(war);
            return TerritoryWardsShown.now().wards();
        }
    }

    private static TerritoryWard ward(int territory) {
        final TerritoryWard ward = mock(TerritoryWard.class);
        when(ward.getTerritoryId()).thenReturn(territory);
        return ward;
    }

    private static <T extends Creature> T at(T creature, int x) {
        when(creature.getX()).thenReturn(x);
        when(creature.getY()).thenReturn(2);
        when(creature.getZ()).thenReturn(3);
        return creature;
    }

    @Test
    void now_shouldShowAWard_whereItStandsOrIsCarried() {
        final Npc standing = at(mock(Npc.class), 1);
        final Player carrier = at(mock(Player.class), 10);
        final TerritoryWard stands = ward(81);
        when(stands.getNpc()).thenReturn(standing);
        final TerritoryWard carried = ward(82);
        when(carried.getPlayer()).thenReturn(carrier);
        final TerritoryWard lost = ward(83);
        when(war.isTWInProgress()).thenReturn(true);
        when(war.getAllTerritoryWards()).thenReturn(List.of(stands, carried, lost));

        assertThat(shown()).containsExactly(new Ward(81, 1, 2, 3), new Ward(82, 10, 2, 3), new Ward(83, 0, 0, 0));
    }

    @Test
    void now_shouldShowNone_outsideOfTheWar() {
        final TerritoryWard ward = ward(81);
        when(war.getAllTerritoryWards()).thenReturn(List.of(ward));

        assertThat(shown()).isEmpty();
    }
}
