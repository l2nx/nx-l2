/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.itemauction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.value.JdbcValueTransactions;
import app.l2nx.engine.core.persistence.value.ValueOutcome;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.repository.ItemAugmentationRepository;
import app.l2nx.highfive.item.repository.ItemRowRepository;
import app.l2nx.highfive.item.repository.UnstoredItem;
import app.l2nx.highfive.itemauction.repository.ItemAuctionFinishTransaction;
import app.l2nx.highfive.itemauction.repository.ItemAuctionRepository;
import app.l2nx.highfive.itemauction.repository.ItemAuctionRow;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemColumns;
import app.l2nx.highfive.repository.pet.PetRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

class ItemAuctionFinishTransactionTest extends RepositoryTest {
    private static final AtomicInteger NPC_IDS = new AtomicInteger(33_000);
    private static final int SWORD = 1;

    private final ItemRepository itemRepository = new ItemRepository(
            JDBC,
            new NamedParameterJdbcTemplate(JDBC_TEMPLATE),
            registry,
            SpringDataJdbc.over(DATA_SOURCE).template(),
            new PetRepository(JDBC, registry));
    private final ItemRowRepository rows = new ItemRowRepository(
            JDBC,
            itemRepository,
            new ItemAugmentationRepository(JDBC, registry),
            new ItemElementalRepository(JDBC, JDBC_TEMPLATE, registry),
            new PetRepository(JDBC, registry));
    private final ItemAuctionRepository auctions = new ItemAuctionRepository(JDBC, registry);
    private final JdbcValueTransactions runner = new JdbcValueTransactions(
            JDBC_TEMPLATE,
            new DataSourceTransactionManager(DATA_SOURCE),
            Runnable::run,
            Clock.fixed(NOW, ZoneOffset.UTC),
            new SimpleMeterRegistry());
    private final int auctionId = auctions.create(ItemAuctionRow.builder()
            .instanceId(NPC_IDS.incrementAndGet())
            .auctionItemId(7)
            .startingTime(NOW)
            .endingTime(NOW.plusSeconds(3600))
            .state(ItemAuctionState.STARTED)
            .build());
    private MockedStatic<ItemData> itemData;

    @BeforeEach
    void bindStaticData() {
        final ItemData items = mock(ItemData.class);
        final ItemTemplate sword = mock(ItemTemplate.class);
        when(items.getTemplate(SWORD)).thenReturn(sword);
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(items);
    }

    @AfterEach
    void releaseStaticData() {
        itemData.close();
    }

    @Test
    void execute_shouldFinishTheAuctionAndPutTheItemInTheOfflineWinnersWarehouse_withItsLedgerRow() {
        final UUID winner = insertCharacter();
        final UUID item = EntityIds.next();

        assertThat(submit(finish(winner, item))).isInstanceOf(ValueOutcome.Committed.class);

        assertThat(state()).isEqualTo("FINISHED");
        assertThat(winner()).isEqualTo(winner);
        assertThat(items(winner)).containsExactly(tuple(item, "WAREHOUSE", 1L));
        assertThat(ledger(winner)).containsExactly(tuple("WAREHOUSE", SWORD, item, 1L));
    }

    @Test
    void execute_shouldRefuseAndDeliverNothingMore_whenTheAuctionIsAlreadyFinished() {
        final UUID winner = insertCharacter();
        final UUID item = EntityIds.next();
        submit(finish(winner, item));

        final ValueOutcome<?> actual = submit(finish(winner, EntityIds.next()));

        assertThat(actual)
                .isEqualTo(ValueOutcome.Refused.builder()
                        .reason(ItemAuctionFinishTransaction.Refusal.ALREADY_FINISHED)
                        .build());
        assertThat(items(winner)).containsExactly(tuple(item, "WAREHOUSE", 1L));
    }

    @Test
    void execute_shouldKeepTheAuctionStartedWithNoItem_whenTheItemCannotBeDelivered() {
        final UUID missing = EntityIds.next();

        assertThat(submit(finish(missing, EntityIds.next()))).isInstanceOf(ValueOutcome.Failed.class);

        assertThat(state()).isEqualTo("STARTED");
        assertThat(items(missing)).isEmpty();
    }

    private ItemAuctionFinishTransaction finish(UUID winner, UUID item) {
        return ItemAuctionFinishTransaction.builder()
                .rows(rows)
                .auctions(auctions)
                .idempotencyKey(EntityIds.next())
                .auctionId(auctionId)
                .winnerId(winner)
                .item(ItemRowState.builder()
                        .itemHandle(1)
                        .itemId(item)
                        .ownerId(winner)
                        .itemTemplateId(SWORD)
                        .count(1)
                        .unstoredRow(UnstoredItem.builder()
                                .columns(ItemColumns.builder()
                                        .id(item)
                                        .ownerId(winner)
                                        .itemTemplateId(SWORD)
                                        .count(1)
                                        .location(ItemLocation.WAREHOUSE)
                                        .build())
                                .elementals(List.of())
                                .build())
                        .build())
                .build();
    }

    private ValueOutcome<?> submit(ItemAuctionFinishTransaction finish) {
        final List<ValueOutcome<?>> outcomes = new ArrayList<>();
        runner.submit(finish, Runnable::run, outcomes::add);
        return outcomes.getFirst();
    }

    private UUID winner() {
        return JDBC.sql("SELECT winner_character_id FROM item_auctions WHERE id = ?")
                .param(auctionId)
                .query(UUID.class)
                .single();
    }

    private String state() {
        return JDBC.sql("SELECT state FROM item_auctions WHERE id = ?")
                .param(auctionId)
                .query(String.class)
                .single();
    }

    private static List<Tuple> items(UUID ownerId) {
        return JDBC.sql("SELECT id, location, count FROM items WHERE owner_id = ?")
                .param(ownerId)
                .query((rs, rowNum) ->
                        tuple(rs.getObject("id", UUID.class), rs.getString("location"), rs.getLong("count")))
                .list();
    }

    private static List<Tuple> ledger(UUID holderId) {
        return JDBC.sql("SELECT holder_type, item_template_id, item_id, delta FROM value_ledger WHERE holder_id = ?")
                .param(holderId)
                .query((rs, rowNum) -> tuple(
                        rs.getString("holder_type"),
                        rs.getInt("item_template_id"),
                        rs.getObject("item_id", UUID.class),
                        rs.getLong("delta")))
                .list();
    }
}
