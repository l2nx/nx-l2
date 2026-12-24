/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TryOnOffersShownTest {
    private static final int LIST_ID = 1;
    private static final int WEARABLE = 1_001;
    private static final int ABOVE_EXPERTISE = 1_002;
    private static final int NOT_EQUIPABLE = 1_003;

    @Test
    void of_shouldListTheEquipableItemsWithinTheExpertise() {
        final List<ItemTemplate> templates = List.of(
                template(WEARABLE, CrystalType.D, true),
                template(ABOVE_EXPERTISE, CrystalType.C, true),
                template(NOT_EQUIPABLE, CrystalType.NONE, false));

        final TryOnOffersShown actual = WorldLoopExtension.callInPass(() -> {
            final BuyListHolder holder = new BuyListHolder(LIST_ID);
            templates.forEach(template -> holder.addProduct(new Product(LIST_ID, template, 10, -1, -1)));
            return TryOnOffersShown.of(holder, CrystalType.D.getLevel(), 1_000);
        });

        assertThat(actual.itemTemplateIds()).containsExactly(WEARABLE);
    }

    private static ItemTemplate template(int id, CrystalType grade, boolean equipable) {
        final ItemTemplate template = mock(ItemTemplate.class);
        when(template.getId()).thenReturn(id);
        when(template.getCrystalType()).thenReturn(grade);
        when(template.isEquipable()).thenReturn(equipable);
        return template;
    }
}
