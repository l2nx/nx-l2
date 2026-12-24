/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.territory.view.TerritoryWarShown.Owner;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
class TerritoryWarShownTest {
    private static final int CASTLE = 3;
    private static final int TERRITORY = 83;
    private static final int VIEWER = 7;
    private static final Instant START = Instant.ofEpochSecond(1_000);
    private static final TerritoryView VIEW = new TerritoryView(TERRITORY, "Giran", "Lords", List.of(81, 83));

    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final CastleManager castles = mock(CastleManager.class);
    private final Player viewer = mock(Player.class);
    private final Clan ofViewer = mock(Clan.class);

    @BeforeEach
    void aTerritoryOfTheLords() {
        final Clan lords = mock(Clan.class);
        when(lords.getName()).thenReturn("Lords");
        when(lords.getLeaderName()).thenReturn("Al");
        when(lords.getAllyName()).thenReturn("Ally");
        final Territory territory = mock(Territory.class);
        when(territory.getTerritoryId()).thenReturn(TERRITORY);
        when(territory.getCastleId()).thenReturn(CASTLE);
        when(territory.getOwnerClan()).thenReturn(lords);
        when(territory.getOwnedWardIds()).thenReturn(List.of(81, 83));
        when(war.getTerritory(CASTLE)).thenReturn(territory);
        when(war.getAllTerritories()).thenReturn(List.of(territory));
        when(war.getTWStartTimeInMillis()).thenReturn(START.toEpochMilli());
        final Castle castle = mock(Castle.class);
        when(castle.getName()).thenReturn("Giran");
        when(castles.getCastleById(CASTLE)).thenReturn(castle);
        when(viewer.getObjectId()).thenReturn(VIEWER);
        when(viewer.getClan()).thenReturn(ofViewer);
    }

    private <T> T withTheWar(Supplier<T> asked) {
        try (MockedStatic<TerritoryWarManager> wars = mockStatic(TerritoryWarManager.class);
                MockedStatic<CastleManager> residences = mockStatic(CastleManager.class)) {
            wars.when(TerritoryWarManager::getInstance).thenReturn(war);
            residences.when(CastleManager::getInstance).thenReturn(castles);
            return asked.get();
        }
    }

    @Test
    void of_shouldCountWhoFights_andKnowTheClanOfTheViewer() {
        when(war.getRegisteredClans(CASTLE)).thenReturn(List.of(mock(Clan.class), ofViewer));
        when(war.getRegisteredMercenaries(CASTLE)).thenReturn(List.of(VIEWER + 1));

        assertThat(withTheWar(() -> TerritoryWarShown.of(CASTLE, viewer)))
                .isEqualTo(TerritoryWarShown.builder()
                        .territoryId(TERRITORY)
                        .owner(new Owner("Lords", "Al", "Ally"))
                        .clans(2)
                        .mercenaries(1)
                        .start(START)
                        .now(ClockBridge.wallClock().instant())
                        .clanRegistered(true)
                        .territories(List.of(VIEW))
                        .build());
    }

    @Test
    void of_shouldKnowAViewerWhoFightsAlone() {
        when(viewer.getClan()).thenReturn(null);
        when(war.getRegisteredClans(CASTLE)).thenReturn(List.of());
        when(war.getRegisteredMercenaries(CASTLE)).thenReturn(List.of(VIEWER));

        final TerritoryWarShown shown = withTheWar(() -> TerritoryWarShown.of(CASTLE, viewer));

        assertThat(shown.playerRegistered()).isTrue();
        assertThat(shown.clanRegistered()).isFalse();
    }

    @Test
    void territories_shouldBeThoseOfClans_withTheStartOfTheWar() {
        assertThat(withTheWar(TerritoriesShown::now)).isEqualTo(new TerritoriesShown(List.of(VIEW), START));
    }
}
