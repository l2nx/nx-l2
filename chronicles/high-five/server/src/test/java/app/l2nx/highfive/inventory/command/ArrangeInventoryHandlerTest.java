/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.inventory.command.ArrangeInventory.Place;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ArrangeInventoryHandlerTest {
    private static final int ITEM = 7;

    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Player player = mock(Player.class);
    private final Item item = mock(Item.class);

    @BeforeEach
    void setUp() {
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getItemByObjectId(ITEM)).thenReturn(item);
    }

    @Test
    void handle_shouldPutAnItemOfTheBagIntoItsPlace() {
        when(item.getItemLocation()).thenReturn(ItemLocation.INVENTORY);

        arrange();

        verify(inventory).arrange(item, 3);
    }

    @Test
    void handle_shouldLeaveAWornItemWhereItIsWorn() {
        when(item.getItemLocation()).thenReturn(ItemLocation.PAPERDOLL);

        arrange();

        verify(inventory, never()).arrange(any(), anyInt());
    }

    // The second place names an item the player has not.
    private void arrange() {
        new ArrangeInventoryHandler()
                .handle(player, new ArrangeInventory(List.of(new Place(ITEM, 3), new Place(ITEM + 1, 4))));
    }
}
