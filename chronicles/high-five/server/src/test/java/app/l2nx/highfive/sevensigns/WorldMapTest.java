/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.view.MapShown;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class WorldMapTest {
    @Test
    void open_shouldShowTheMapWithThePeriod() {
        final Player player = mock(Player.class);
        final SevenSigns sevenSigns = mock(SevenSigns.class);
        when(sevenSigns.getCurrentPeriod()).thenReturn(3);
        try (MockedStatic<SevenSigns> statics = mockStatic(SevenSigns.class)) {
            statics.when(SevenSigns::getInstance).thenReturn(sevenSigns);
            WorldMap.open(player);
            WorldMap.open(player, 1863);
            WorldMap.openLast(player);
        }

        verify(player).tell(new MapShown(1665, 3));
        verify(player).tell(new MapShown(1863, 3));
        verify(player).tell(new MapShown(-1, 3));
    }
}
