/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.util.DocumentItem;
import java.io.File;
import org.junit.jupiter.api.Test;

class SpitefulSoulRecipeTest {
    private static final int RECIPE = 14854;

    @Test
    void isTradeable_shouldLetTheLeaderHandTheRecipeOver() {
        assertThat(recipe().isTradeable()).isTrue();
    }

    @Test
    void recipe_shouldBeNeitherDroppedNorSoldNorStored() {
        final ItemTemplate actual = recipe();

        assertThat(actual.isDropable()).as("dropped").isFalse();
        assertThat(actual.isSellable()).as("sold").isFalse();
        assertThat(actual.isDepositable()).as("stored").isFalse();
    }

    private static ItemTemplate recipe() {
        final DocumentItem document = new DocumentItem(new File("data/stats/items/14800-14899.xml"));
        document.parse();
        return document.getItemList().stream()
                .filter(item -> item.getId() == RECIPE)
                .findFirst()
                .orElseThrow();
    }
}
