/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.item;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.ItemVariableRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemVariable;
import app.l2nx.highfive.repository.pet.PetRepository;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ItemVariableRepositoryTest extends RepositoryTest {
    private final ItemVariableRepository repository = new ItemVariableRepository(JDBC, registry);
    private final ItemRepository items = new ItemRepository(
            JDBC, registry, SpringDataJdbc.over(DATA_SOURCE).template(), new PetRepository(JDBC, registry));

    @Nested
    class FindAll {
        @Test
        void findAll_shouldReturnOnlyTheItemsVariables() {
            final int item =
                    itemWith(ItemVariable.builder().name("a").content("1").build());
            itemWith(ItemVariable.builder().name("b").content("2").build());

            assertThat(repository.findAll(item)).containsExactly(Map.entry("a", "1"));
        }
    }

    private int itemWith(ItemVariable variable) {
        final UUID id = EntityIds.next();
        items.save(ItemEntity.builder()
                .id(id)
                .ownerId(insertCharacter())
                .itemTemplateId(1)
                .count(1)
                .location(ItemLocation.INVENTORY)
                .locationSlot(0)
                .variables(Set.of(variable))
                .build());
        return registry.handleOf(id);
    }
}
