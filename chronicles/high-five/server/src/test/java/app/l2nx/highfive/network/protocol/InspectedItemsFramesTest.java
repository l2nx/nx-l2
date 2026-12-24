/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.item.view.InventoryInspected;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Frames;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Frames;
import app.l2nx.highfive.warehouse.view.WarehouseInspected;
import java.util.List;
import org.junit.jupiter.api.Test;

/** An item differs between the clients, all around it does not. */
class InspectedItemsFramesTest {
    private static final ItemView ITEM = ItemView.builder()
            .handle(9)
            .itemTemplateId(8)
            .count(1)
            .enchantOptions(List.of())
            .build();
    private static final String NAME = "41006c000000";
    private static final InventoryInspected BAG = new InventoryInspected("Al", 80, List.of(ITEM));
    private static final WarehouseInspected WAREHOUSE = new WarehouseInspected("Al", 100, List.of(ITEM));

    private static void assertFrames(String bag, String warehouse) {
        final String bagHead = "9a" + NAME + "50000000" + "0100" + "0100";
        assertThat(bag).startsWith(bagHead);
        final String item = bag.substring(bagHead.length());
        assertThat(item).isNotEmpty();
        assertThat(warehouse).isEqualTo("9b" + NAME + "6400000000000000" + "0100" + item + "09000000");
    }

    @Test
    void inspectedItems_shouldHaveTheSameFrameInBothClients() {
        assertFrames(P267Frames.of(BAG), P267Frames.of(WAREHOUSE));
        assertFrames(P557Frames.of(BAG), P557Frames.of(WAREHOUSE));
    }
}
