/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrExtraUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.UserInfo;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class OwnStateMappingTest {
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);

    @AfterEach
    void closeVehicle() {
        ships.close();
    }

    private final MockedStatic<Helm> helm = mockStatic(Helm.class);

    @AfterEach
    void closeHelm() {
        helm.close();
    }

    @Test
    void ownState_shouldBeTheTwoPacketsOfTheViewersCharacter() {
        final Player player = mock(Player.class);
        final GameClient viewer = mock(GameClient.class);
        when(viewer.getPlayer()).thenReturn(player);
        when(player.getMovementSpeedMultiplier()).thenReturn(1.0);
        final ViewMapping<?> row = new CharacterMappers()
                .rows().stream()
                        .filter(candidate -> candidate.event() == OwnStateShown.class)
                        .findFirst()
                        .orElseThrow();

        final OwnStateShown event = OwnStateShown.of(player);
        assertThat(row.variant(event, viewer)).isNull();
        try (MockedStatic<TerritoryWarManager> territories = mockStatic(TerritoryWarManager.class)) {
            territories.when(TerritoryWarManager::getInstance).thenReturn(mock(TerritoryWarManager.class));

            assertThat((List<?>) row.map(event, viewer))
                    .hasExactlyElementsOfTypes(UserInfo.class, ExBrExtraUserInfo.class);
        }
    }
}
