/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.items;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.message.ServerText;
import org.junit.jupiter.api.Test;

class DisguiseTest {
    private static final int GLUDIO_SCROLL = 13_677;
    private static final int GLUDIO = 81;

    @Test
    void onItemUse_shouldSayThatItDoesNotWork_andUseNothingUp() {
        final Player player = mock(Player.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        final Item scroll = mock(Item.class);
        when(scroll.getId()).thenReturn(GLUDIO_SCROLL);
        final TerritoryWarManager wars = mock(TerritoryWarManager.class);
        when(wars.getRegisteredTerritoryId(player)).thenReturn(GLUDIO);

        try (var managers = mockStatic(TerritoryWarManager.class)) {
            managers.when(TerritoryWarManager::getInstance).thenReturn(wars);

            assertThat(new Disguise().onItemUse(player, scroll, false)).isFalse();
        }

        verify(player).tell(ServerText.DISGUISE_NOT_WORKING);
        verify(player, never()).useUp(any(), any(), anyLong());
        verify(player, never()).getInventory();
    }
}
