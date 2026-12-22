/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.network.holders.TradeItem;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.StoreTestObjects;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class StoreItemsTest {
    private final HeldItems items = new HeldItems();
    private final Player owner = items.player(80, 20, 1_000);

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(items::forgetTheItems);
        items.close();
    }

    // The owner would send the row back, and the server refuse it without a word.
    @Test
    void onSaleAgain_shouldLeaveOutWhatTheOwnerCannotSellNow_whileTheCustomerStillSeesIt() {
        WorldLoopExtension.runInPass(() -> {
            final Item free = items.hold(owner.getInventory(), items.template(20_000_061, "is_stackable", true), 10);
            final Item stone = items.hold(owner.getInventory(), items.template(20_000_062, "is_stackable", true), 1);
            StoreTestObjects.putOnSale(owner, free, 10, 5);
            StoreTestObjects.putOnSale(owner, stone, 1, 5);
            EnchantWindows.openWithStone(owner, stone);

            assertThat(StoreItems.onSaleAgain(owner))
                    .extracting(TradeItem::getObjectId)
                    .containsExactly(free.getObjectId());
            assertThat(StoreItems.onSale(owner))
                    .extracting(TradeItem::getObjectId)
                    .containsExactly(free.getObjectId(), stone.getObjectId());
        });
    }
}
