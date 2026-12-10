/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.item;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ItemElementalRepositoryTest extends RepositoryTest {

    private final ItemElementalRepository repository = new ItemElementalRepository(JDBC, JDBC_TEMPLATE, registry);

    @Nested
    class FindAll {
        @Test
        void findAll_shouldBeEmpty_whenNoElementals() {
            assertThat(repository.findAll(newItem())).isEmpty();
        }
    }

    private int newItem() {
        return registry.handleOf(insertItem(insertCharacter(), 1, 1));
    }
}
