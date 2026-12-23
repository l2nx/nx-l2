/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.inventory.view.LinkedItemShown;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ShowLinkedItemHandlerTest {
    private static final int ITEM = 7;
    private static final ItemView VIEW =
            ItemView.builder().handle(ITEM).enchantOptions(List.of()).build();

    private final Player player = mock(Player.class);
    private final Item item = mock(Item.class);

    @Test
    void handle_shouldShowAnItemItsOwnerHasLinked() {
        when(item.isPublished()).thenReturn(true);

        ask(item);

        verify(player).tell(new LinkedItemShown(VIEW));
    }

    @Test
    void handle_shouldTellNothingOfAnItemNobodyLinked() {
        ask(item);

        verify(player, never()).tell(any(ViewEvent.class));
    }

    @Test
    void handle_shouldTellNothing_whenTheItemIsGone() {
        ask(null);

        verify(player, never()).tell(any(ViewEvent.class));
    }

    private void ask(Item found) {
        try (MockedStatic<LiveItems> live = mockStatic(LiveItems.class);
                MockedStatic<ItemViews> views = mockStatic(ItemViews.class)) {
            live.when(() -> LiveItems.find(ITEM)).thenReturn(found);
            views.when(() -> ItemViews.of(item)).thenReturn(VIEW);
            new ShowLinkedItemHandler().handle(player, new ShowLinkedItem(ITEM));
        }
    }
}
