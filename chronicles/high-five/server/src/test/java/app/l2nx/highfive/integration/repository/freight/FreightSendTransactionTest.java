/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.freight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.value.JdbcValueTransactions;
import app.l2nx.engine.core.persistence.value.ValueOutcome;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.freight.repository.FreightSendTransaction;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.repository.ItemAugmentationRepository;
import app.l2nx.highfive.item.repository.ItemRowRepository;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

@ResourceLock("GameSettings.ITEM")
class FreightSendTransactionTest extends RepositoryTest {
    private static final int SWORD = 1;
    private static final int ARROW = 17;
    private static final int ADENA = 57;
    private static final long FEE = 100;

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
    private final JdbcValueTransactions runner = new JdbcValueTransactions(
            JDBC_TEMPLATE,
            new DataSourceTransactionManager(DATA_SOURCE),
            Runnable::run,
            Clock.fixed(NOW, ZoneOffset.UTC),
            new SimpleMeterRegistry());
    private final UUID sender = insertCharacter();
    private final UUID receiver = insertCharacter();
    private final UUID sword = insertItem(sender, SWORD, 1);
    private final UUID arrows = insertItem(sender, ARROW, 10);
    private final UUID adena = insertItem(sender, ADENA, 1_000);
    private MockedStatic<ItemData> itemData;
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    @BeforeEach
    void bindStaticData() {
        final ItemData items = mock(ItemData.class);
        for (int id : List.of(SWORD, ARROW, ADENA)) {
            final ItemTemplate template = mock(ItemTemplate.class);
            when(template.getId()).thenReturn(id);
            when(template.isStackable()).thenReturn(id != SWORD);
            when(items.getTemplate(id)).thenReturn(template);
        }
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(items);
    }

    @AfterEach
    void releaseStaticData() {
        itemData.close();
        maxAdena.close();
    }

    @Test
    void execute_shouldMoveTheItemsIntoTheOfflineFreightAndTakeTheFee_withTheLedgerOfEverySide() {
        final UUID stack = insertFreight(receiver, ARROW, 5);

        final ValueOutcome<?> actual = submit(send(EntityIds.next(), 200));

        assertThat(actual).isInstanceOf(ValueOutcome.Committed.class);
        assertThat(holdings())
                .containsExactlyInAnyOrder(
                        tuple(sender, "INVENTORY", ARROW, 6L),
                        tuple(sender, "INVENTORY", ADENA, 900L),
                        tuple(receiver, "FREIGHT", SWORD, 1L),
                        tuple(receiver, "FREIGHT", ARROW, 9L));
        assertThat(count(stack)).isEqualTo(9);
        assertThat(ledger())
                .containsExactlyInAnyOrder(
                        tuple("INVENTORY", sender, SWORD, -1L),
                        tuple("FREIGHT", receiver, SWORD, 1L),
                        tuple("INVENTORY", sender, ARROW, -4L),
                        tuple("FREIGHT", receiver, ARROW, 4L),
                        tuple("INVENTORY", sender, ADENA, -FEE));
    }

    @Test
    void execute_shouldChangeNoSide_whenTheSecondItemCannotBeWritten_andMoveOnceOnTheRetryWithTheSameKey() {
        final FreightSendTransaction send = send(EntityIds.next(), 200);
        final UUID stranger = insertCharacter();
        setOwner(arrows, stranger);

        assertThat(submit(send)).as("the failed send").isInstanceOf(ValueOutcome.Failed.class);
        assertThat(holdings())
                .as("the failed send")
                .containsExactlyInAnyOrder(
                        tuple(sender, "INVENTORY", SWORD, 1L), tuple(sender, "INVENTORY", ADENA, 1_000L));
        assertThat(ledger()).as("the failed send").isEmpty();

        setOwner(arrows, sender);
        assertThat(submit(send)).as("the retry").isInstanceOf(ValueOutcome.Committed.class);
        assertThat(submit(send)).as("the repeat").isInstanceOf(ValueOutcome.Replayed.class);
        assertThat(holdings())
                .as("the repeat")
                .containsExactlyInAnyOrder(
                        tuple(sender, "INVENTORY", ARROW, 6L),
                        tuple(sender, "INVENTORY", ADENA, 900L),
                        tuple(receiver, "FREIGHT", SWORD, 1L),
                        tuple(receiver, "FREIGHT", ARROW, 4L));
    }

    @Test
    void execute_shouldRefuseAndChangeNothing_whenTheOfflineFreightHasNoRoom() {
        // The arrows merge into this stack; the sword needs a row of its own, which the freight lacks.
        insertFreight(receiver, ARROW, 5);

        final ValueOutcome<?> actual = submit(send(EntityIds.next(), 1));

        assertThat(actual)
                .isEqualTo(ValueOutcome.Refused.builder()
                        .reason(FreightSendTransaction.Refusal.FREIGHT_FULL)
                        .build());
        assertThat(count(arrows)).isEqualTo(10);
        assertThat(count(adena)).isEqualTo(1_000);
    }

    @Test
    void execute_shouldWriteTheOnlineFreightStackAbsolutely_fromTheCountMemoryHolds() {
        final UUID stack = insertFreight(receiver, ARROW, 5);
        // Memory holds more than the row: the stack took in arrows since the receiver's last save.
        final FreightSendTransaction send = send(EntityIds.next(), 200).toBuilder()
                .receiverStacks(List.of(state(stack, receiver, ARROW, 7)))
                .build();

        assertThat(submit(send)).isInstanceOf(ValueOutcome.Committed.class);
        assertThat(count(stack)).isEqualTo(11);
    }

    private FreightSendTransaction send(UUID idempotencyKey, int freightSlots) {
        return FreightSendTransaction.builder()
                .rows(rows)
                .idempotencyKey(idempotencyKey)
                .senderId(sender)
                .receiverId(receiver)
                .items(List.of(
                        new ReservedItem(state(sword, sender, SWORD, 1), 1),
                        new ReservedItem(state(arrows, sender, ARROW, 10), 4)))
                .fee(state(adena, sender, ADENA, 1_000))
                .feeAmount(FEE)
                .freightSlots(freightSlots)
                .build();
    }

    private ValueOutcome<?> submit(FreightSendTransaction send) {
        final List<ValueOutcome<?>> outcomes = new ArrayList<>();
        runner.submit(send, Runnable::run, outcomes::add);
        return outcomes.getFirst();
    }

    private static ItemRowState state(UUID itemId, UUID ownerId, int itemTemplateId, long count) {
        return ItemRowState.builder()
                .itemHandle(itemId.hashCode())
                .itemId(itemId)
                .ownerId(ownerId)
                .itemTemplateId(itemTemplateId)
                .count(count)
                .build();
    }

    private static UUID insertFreight(UUID ownerId, int itemTemplateId, long count) {
        final UUID id = insertItem(ownerId, itemTemplateId, count);
        JDBC.sql("UPDATE items SET location = 'FREIGHT', location_slot = NULL WHERE id = ?")
                .param(id)
                .update();
        return id;
    }

    private static void setOwner(UUID itemId, UUID ownerId) {
        JDBC.sql("UPDATE items SET owner_id = ? WHERE id = ?")
                .param(ownerId)
                .param(itemId)
                .update();
    }

    private static long count(UUID itemId) {
        return JDBC.sql("SELECT count FROM items WHERE id = ?")
                .param(itemId)
                .query(Long.class)
                .single();
    }

    private List<Tuple> holdings() {
        return JDBC.sql("""
            SELECT owner_id, location, item_template_id, count FROM items
            WHERE owner_id IN (?, ?)\
            """)
                .param(sender)
                .param(receiver)
                .query((rs, rowNum) -> tuple(
                        rs.getObject("owner_id", UUID.class),
                        rs.getString("location"),
                        rs.getInt("item_template_id"),
                        rs.getLong("count")))
                .list();
    }

    private List<Tuple> ledger() {
        return JDBC.sql("""
            SELECT holder_type, holder_id, item_template_id, delta FROM value_ledger
            WHERE holder_id IN (?, ?)\
            """)
                .param(sender)
                .param(receiver)
                .query((rs, rowNum) -> tuple(
                        rs.getString("holder_type"),
                        rs.getObject("holder_id", UUID.class),
                        rs.getInt("item_template_id"),
                        rs.getLong("delta")))
                .list();
    }
}
