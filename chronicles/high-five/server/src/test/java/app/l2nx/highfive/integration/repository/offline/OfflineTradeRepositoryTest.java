/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.offline;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class OfflineTradeRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final OfflineTradeItemRepository items = DATA.repository(OfflineTradeItemRepository.class);

    private static OfflineTradeItem buy(UUID characterId, int itemTemplateId, int sortOrder) {
        return OfflineTradeItem.builder()
                .id(OfflineTradeItem.Key.builder()
                        .characterId(characterId)
                        .itemId(null)
                        .targetId(itemTemplateId)
                        .build())
                .itemCount(3)
                .price(9)
                .sortOrder(sortOrder)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheItemsOfThatTrader_inListOrder() {
            final UUID characterId = insertCharacter();
            final UUID otherId = insertCharacter();
            DATA.template()
                    .insertAll(List.of(
                            new OfflineTrade(characterId, NOW, PrivateStoreType.BUY, null),
                            new OfflineTrade(otherId, NOW, PrivateStoreType.BUY, null)));
            final OfflineTradeItem second = buy(characterId, 1864, 2);
            final OfflineTradeItem first = buy(characterId, 1868, 1);
            DATA.template().insertAll(List.of(second, first, buy(otherId, 1864, 1)));

            assertThat(items.findAllByCharacterId(characterId)).containsExactly(first, second);
        }
    }
}
