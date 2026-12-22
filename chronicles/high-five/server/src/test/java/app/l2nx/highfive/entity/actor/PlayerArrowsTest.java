/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doCallRealMethod;

import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerArrowsTest {
    private static final int ARROWS = 20_000_071;

    private final HeldItems items = new HeldItems();

    @AfterEach
    void tearDown() {
        items.close();
    }

    @ParameterizedTest(name = "bolts={0}")
    @ValueSource(booleans = {false, true})
    void reduceArrowCount_shouldTakeOneAtATime_andEmptyTheHandAfterTheLast(boolean bolts) {
        final Player archer = items.player(80, 20, 1_000);
        doCallRealMethod().when(archer).reduceArrowCount(bolts);
        final PlayerInventory bag = archer.getInventory();

        WorldLoopExtension.runInPass(() -> {
            final Item arrows = items.hold(bag, items.template(ARROWS, "is_stackable", true), 2);
            bag.setPaperdollItem(Inventory.PAPERDOLL_LHAND, arrows);

            archer.reduceArrowCount(bolts);

            assertThat(arrows.getCount()).isEqualTo(1);
            assertThat(bag.getPaperdollItem(Inventory.PAPERDOLL_LHAND)).isSameAs(arrows);

            archer.reduceArrowCount(bolts);

            assertThat(bag.getInventoryItemCount(ARROWS, -1)).isZero();
            assertThat(bag.getPaperdollItem(Inventory.PAPERDOLL_LHAND)).isNull();
        });
    }
}
