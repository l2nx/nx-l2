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

    private static void assertFrames(String bag, String bagHead, String warehouse, String warehouseHead) {
        assertThat(bag).startsWith(bagHead);
        final String item = bag.substring(bagHead.length());
        assertThat(item).isNotEmpty();
        assertThat(warehouse).isEqualTo(warehouseHead + item + "09000000");
    }

    @Test
    void inspectedItems_shouldBeOneFrame_inHighFive() {
        assertFrames(
                P267Frames.of(BAG),
                "9a" + NAME + "50000000" + "0100" + "0100",
                P267Frames.of(WAREHOUSE),
                "9b" + NAME + "6400000000000000" + "0100");
    }

    @Test
    void inspectedItems_shouldBeAHeaderAndAPage_in557() {
        assertFrames(
                P557Frames.of(BAG),
                "9a01" + NAME + "50000000" + "0000" + "01000000" + "|" + "9a02" + "01000000" + "01000000",
                P557Frames.of(WAREHOUSE),
                "9b01" + NAME + "6400000000000000" + "01000000" + "|" + "9b02" + "01000000" + "01000000");
    }
}
