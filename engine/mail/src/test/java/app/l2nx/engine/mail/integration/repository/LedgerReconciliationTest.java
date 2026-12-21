/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail.integration.repository;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.value.ValueOutcome;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.engine.mail.MailSettings;
import app.l2nx.engine.mail.MailType;
import app.l2nx.engine.mail.NewItem;
import app.l2nx.engine.mail.Reservation;
import app.l2nx.engine.mail.SystemMail;
import app.l2nx.engine.mail.fixture.FakeItems;
import app.l2nx.engine.mail.fixture.MailWorld;
import app.l2nx.engine.mail.repository.CancelTransaction;
import app.l2nx.engine.mail.repository.CharacterDeletedTransaction;
import app.l2nx.engine.mail.repository.ExpireTransaction;
import app.l2nx.engine.mail.repository.ReceiveTransaction;
import app.l2nx.engine.mail.repository.ReturnTransaction;
import app.l2nx.engine.mail.repository.SendTransaction;
import app.l2nx.engine.mail.repository.SystemSendTransaction;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LedgerReconciliationTest {
    static final int ARROW = 17;
    static final int SWORD = 1000;

    private static final String UNRECONCILED = """
        SELECT coalesce(l.holder_id, i.mail_id) AS mail_id, coalesce(l.item_id, i.id) AS item_id,
               coalesce(l.delta, 0) AS ledger, coalesce(i.count, 0) AS live
        FROM (SELECT holder_id, item_id, sum(delta) AS delta
              FROM value_ledger
              WHERE holder_type = 'MAIL'
              GROUP BY holder_id, item_id) l
        FULL JOIN (SELECT id, mail_id, count FROM items WHERE mail_id IS NOT NULL) i
            ON i.mail_id = l.holder_id AND i.id = l.item_id
        WHERE coalesce(l.delta, 0) <> coalesce(i.count, 0)
        """;

    @AutoClose
    private final MailWorld world = new MailWorld(MailSettings.defaults());

    private final UUID sender = world.character("Sender");
    private final UUID receiver = world.character("Receiver");
    private UUID mailId;

    @BeforeEach
    void sendASwordAndPartOfAStack() {
        final ItemRowState adena = stored(FakeItems.ADENA, 1_000);
        final ItemRowState sword = stored(SWORD, 1);
        final ItemRowState arrows = stored(ARROW, 50);
        final Reservation reservation = Reservation.builder()
                .characterId(sender)
                .items(List.of(new ReservedItem(sword, 1), new ReservedItem(arrows, 20)))
                .adena(adena)
                .adenaAmount(100)
                .snapshots(List.of(snapshot(0, SWORD, 1), snapshot(1, ARROW, 20)))
                .build();
        mailId = committed(world.run(SendTransaction.builder()
                        .writer(world.writer)
                        .idempotencyKey(EntityIds.next())
                        .senderId(sender)
                        .senderName("Sender")
                        .receiverName("Receiver")
                        .subject("Hello")
                        .reservation(reservation)
                        .build()))
                .mailId();
    }

    @AfterEach
    void assertTheLedgerReconciles() {
        assertThat(world.jdbc
                        .sql("SELECT count(*) FROM value_ledger WHERE holder_type = 'MAIL'")
                        .query(Integer.class)
                        .single())
                .isPositive();
        assertThat(world.jdbc.sql(UNRECONCILED).query().listOfRows())
                .as("ledger against live mail items")
                .isEmpty();
    }

    @Test
    void send_shouldRecordWhatEntersTheMail() {
        assertThat(world.store.itemsInMail(mailId)).hasSize(2);
    }

    @Test
    void receive_shouldRecordWhatLeavesTheMail_whenAStackMergesAndAWholeRowMoves() {
        world.give(receiver, ARROW, 5);

        committed(world.run(ReceiveTransaction.builder()
                .writer(world.writer)
                .idempotencyKey(EntityIds.next())
                .mailId(mailId)
                .receiver(IncomingTargets.builder()
                        .characterId(receiver)
                        .stacks(List.of())
                        .build())
                .senderId(sender)
                .charge(false)
                .build()));

        assertThat(world.store.itemsInMail(mailId)).isEmpty();
    }

    @Test
    void returnMail_shouldRecordTheMoveIntoTheReturnedMail() {
        committed(world.run(ReturnTransaction.builder()
                .writer(world.writer)
                .idempotencyKey(EntityIds.next())
                .mailId(mailId)
                .receiverId(receiver)
                .build()));

        assertThat(world.store.itemsInMail(mailId)).isEmpty();
    }

    @Test
    void cancel_shouldRecordWhatGoesBackToTheSender() {
        committed(world.run(CancelTransaction.builder()
                .writer(world.writer)
                .idempotencyKey(EntityIds.next())
                .mailId(mailId)
                .sender(IncomingTargets.builder()
                        .characterId(sender)
                        .stacks(List.of())
                        .build())
                .build()));

        assertThat(world.store.itemsInMail(mailId)).isEmpty();
    }

    @Test
    void expire_shouldRecordWhatGoesToTheWarehouse() {
        world.clock.advanceWall(world.settings.expiry().plus(Duration.ofMinutes(1)));

        committed(world.run(ExpireTransaction.builder()
                .writer(world.writer)
                .idempotencyKey(EntityIds.next())
                .mailId(mailId)
                .ownerId(sender)
                .build()));

        assertThat(world.store.itemsInMail(mailId)).isEmpty();
    }

    @Test
    void characterDeleted_shouldRecordTheReturnedAndTheDestroyedAttachments() {
        committed(world.run(new SystemSendTransaction(
                world.writer,
                SystemMail.builder()
                        .receiverId(receiver)
                        .type(MailType.BIRTHDAY)
                        .subject("Happy birthday")
                        .items(List.of(NewItem.builder()
                                .itemTemplateId(ARROW)
                                .count(20)
                                .build()))
                        .idempotencyKey(EntityIds.next())
                        .build())));

        committed(world.run(CharacterDeletedTransaction.builder()
                .writer(world.writer)
                .idempotencyKey(EntityIds.next())
                .characterId(receiver)
                .build()));

        assertThat(world.store.itemsInMail(mailId)).isEmpty();
    }

    private <R> R committed(ValueOutcome<R> outcome) {
        assertThat(outcome).isInstanceOf(ValueOutcome.Committed.class);
        return ((ValueOutcome.Committed<R>) outcome).result();
    }

    private ItemRowState stored(int itemTemplateId, long count) {
        return ItemRowState.builder()
                .itemId(world.give(sender, itemTemplateId, count))
                .ownerId(sender)
                .itemTemplateId(itemTemplateId)
                .count(count)
                .build();
    }

    private static AttachmentSnapshot snapshot(int slot, int itemTemplateId, long count) {
        return AttachmentSnapshot.builder()
                .slot(slot)
                .itemTemplateId(itemTemplateId)
                .count(count)
                .enchantOptions(List.of())
                .build();
    }
}
