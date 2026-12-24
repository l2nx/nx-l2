/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class RecolorTitleHandlerTest {
    private static final int ITEM = 7;
    private static final int MINT_GREEN = 0x00FCA0;

    private final Player player = mock(Player.class);
    private final PlayerAppearance appearance = mock(PlayerAppearance.class);
    private final EtcItem template = mock(EtcItem.class);
    private final Item item = mock(Item.class);

    @BeforeEach
    void aPlayerWithTheItem() {
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemByObjectId(ITEM)).thenReturn(item);
        when(item.getEtcItem()).thenReturn(template);
        when(template.getHandlerName()).thenReturn("NicknameColor");
        when(player.getInventory()).thenReturn(inventory);
        when(player.getAppearance()).thenReturn(appearance);
    }

    private void recolor(int color, boolean charged) {
        try (MockedStatic<Items> items = mockStatic(Items.class)) {
            items.when(() -> Items.charge(any(), eq(player), eq(item), anyLong(), any()))
                    .thenReturn(charged);
            new RecolorTitleHandler().handle(player, new RecolorTitle(ITEM, color, "Title"));
        }
    }

    @Test
    void handle_shouldGiveTheTitleItsColour_forTheItem() {
        recolor(5, true);

        verify(player).setTitle("Title");
        verify(appearance).setTitleColor(MINT_GREEN);
        verify(player).broadcastUserInfo();
    }

    @ParameterizedTest(name = "colour {0}, handler {1}, charged {2}")
    @CsvSource({
        "-1, NicknameColor, true",
        "10, NicknameColor, true",
        "5, ItemSkills, true",
        "5,, true",
        "5, NicknameColor, false"
    })
    void handle_shouldChangeNothing(int color, String handler, boolean charged) {
        when(template.getHandlerName()).thenReturn(handler);

        recolor(color, charged);

        verify(player, never()).setTitle(any());
        verify(appearance, never()).setTitleColor(anyInt());
    }
}
