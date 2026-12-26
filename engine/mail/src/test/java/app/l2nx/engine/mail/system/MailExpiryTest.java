/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.engine.core.persistence.value.item.Holder;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.mail.AttachmentState;
import app.l2nx.engine.mail.MailActor;
import app.l2nx.engine.mail.MailSettings;
import app.l2nx.engine.mail.MailType;
import app.l2nx.engine.mail.fixture.FakeItems;
import app.l2nx.engine.mail.fixture.FakeParticipants;
import app.l2nx.engine.mail.fixture.MailWorld;
import app.l2nx.engine.mail.repository.MailRow;
import app.l2nx.engine.mail.view.MailBox;
import app.l2nx.engine.mail.view.MailChangeType;
import app.l2nx.engine.mail.view.MailDone;
import app.l2nx.engine.mail.view.MailNotice;
import app.l2nx.engine.mail.view.MailStateChanged;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class MailExpiryTest {
    static final int ARROW = 17;
    static final int SWORD = 1000;
    static final Duration FIRST_PAUSE = Duration.ofSeconds(1);

    @AutoClose
    private final MailWorld world = new MailWorld(MailSettings.defaults());

    private final MailExpiry expiry = new MailExpiry(
            world.settings,
            world.scheduler,
            world.clock,
            world.mails,
            world.attachments,
            world.participants,
            world.items,
            world.replayedRows,
            world.submitter,
            world.writer);

    private UUID attachedMail(UUID senderId, UUID receiverId, MailType type) {
        final UUID mailId = world.insert(world.mail(senderId, receiverId)
                .type(type)
                .attachments(AttachmentState.ATTACHED)
                .build());
        world.attach(mailId, SWORD, 1);
        world.attach(mailId, ARROW, 20);
        return mailId;
    }

    private void poll() {
        expiry.poll();
        world.scheduler.runDue();
    }

    @Nested
    class Poll {
        @Test
        void poll_shouldMoveTheAttachmentsToTheSendersWarehouse_whenTheMailIsDue() {
            final UUID sender = world.character("Sender");
            final UUID receiver = world.character("Receiver");
            final UUID stored = UUID.randomUUID();
            world.store.insert(stored, sender, HolderType.WAREHOUSE.name(), null, ARROW, 5);
            final UUID mailId = attachedMail(sender, receiver, MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            final MailRow mail = world.row(mailId);
            assertThat(mail.attachments()).isEqualTo(AttachmentState.EXPIRED);
            assertThat(mail.expiredAt()).isEqualTo(MailWorld.START.plus(Duration.ofHours(360)));
            final Holder warehouse = Holder.warehouse(sender);
            assertThat(world.count(warehouse, SWORD)).isOne();
            assertThat(world.store.itemsOf(warehouse))
                    .filteredOn(row -> row.itemTemplateId() == ARROW)
                    .singleElement()
                    .satisfies(row -> {
                        assertThat(row.itemId()).isEqualTo(stored);
                        assertThat(row.count()).isEqualTo(25);
                    });
            assertThat(world.ledger(HolderType.WAREHOUSE, sender, ARROW)).isEqualTo(20);
            assertThat(world.mails.findReceived(mailId, receiver)).isEmpty();
            assertThat(world.participants.inFlight(sender)).isFalse();
        }

        @Test
        void poll_shouldLeaveTheMailDue_whenTheOwnerIsLoading() {
            final UUID sender = world.character("Sender");
            final UUID mailId = attachedMail(sender, world.character("Receiver"), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));
            world.participants.startLoading(sender);

            poll();

            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.participants.inFlight(sender)).isFalse();
            world.participants.loaded(sender);
            world.clock.advanceWall(FIRST_PAUSE);
            poll();
            assertThat(world.row(mailId).attachments())
                    .as("a poll after the pause expires it")
                    .isEqualTo(AttachmentState.EXPIRED);
        }

        @Test
        void poll_shouldLeaveTheMailDue_whenTheOwnerIsInAnotherTransaction() {
            final UUID sender = world.character("Sender");
            final UUID mailId = attachedMail(sender, world.character("Receiver"), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));
            world.participants.occupy(sender);

            poll();

            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.participants.inFlight(sender))
                    .as("the other transaction keeps its mark")
                    .isTrue();
            world.participants.end(Set.of(sender));
            world.clock.advanceWall(FIRST_PAUSE);
            poll();
            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.EXPIRED);
        }

        @Test
        void poll_shouldLeaveTheMail_whenItIsNotDueYet() {
            final UUID mailId = attachedMail(world.character("Sender"), world.character("Receiver"), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(359));

            poll();

            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.row(mailId).expiredAt()).isNull();
        }

        @Test
        void poll_shouldGiveSystemMailToTheReceiversWarehouse_whenItIsDue() {
            final UUID receiver = world.character("Receiver");
            attachedMail(null, receiver, MailType.BIRTHDAY);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            assertThat(world.count(Holder.warehouse(receiver), ARROW)).isEqualTo(20);
        }

        @Test
        void poll_shouldGiveTheReceiverTheItems_whenTheSenderWasDeleted() {
            final UUID receiver = world.character("Receiver");
            attachedMail(null, receiver, MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            assertThat(world.count(Holder.warehouse(receiver), SWORD)).isOne();
        }

        @Test
        void poll_shouldDestroyTheAttachments_whenNobodyIsLeftToGetThem() {
            final UUID mailId = attachedMail(null, null, MailType.SYSTEM);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            final MailRow mail = world.row(mailId);
            assertThat(mail.attachments()).isEqualTo(AttachmentState.DESTROYED);
            assertThat(mail.expiredAt()).isNotNull();
            assertThat(world.store.itemsInMail(mailId)).isEmpty();
            assertThat(world.ledger(HolderType.MAIL, mailId, ARROW)).isEqualTo(-20);
        }

        @Test
        void poll_shouldExpireCodMailSooner_whenItHasCashOnDelivery() {
            final UUID sender = world.character("Sender");
            final UUID mailId = world.insert(world.mail(sender, world.character("Receiver"))
                    .attachments(AttachmentState.ATTACHED)
                    .codAdena(500L)
                    .expiresAt(MailWorld.START.plus(world.settings.codExpiry()))
                    .build());
            world.attach(mailId, SWORD, 1);
            world.clock.advanceWall(Duration.ofHours(12));

            poll();

            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.EXPIRED);
            assertThat(world.count(Holder.warehouse(sender), SWORD)).isOne();
        }

        @Test
        void poll_shouldUpdateAnOnlineOwnerAndTellBothSides_whenTheyAreInTheWorld() {
            final MailActor sender = world.online("Sender");
            final MailActor receiver = world.online("Receiver");
            final UUID mailId = attachedMail(sender.characterId(), receiver.characterId(), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            assertThat(world.items.appliedIncoming())
                    .singleElement()
                    .satisfies(rows -> assertThat(rows).hasSize(2));
            assertThat(FakeParticipants.port(sender).events())
                    .containsExactly(
                            MailStateChanged.of(MailBox.SENT, mailId, MailChangeType.DELETED),
                            MailDone.of(MailNotice.EXPIRED_RETURNED));
            assertThat(FakeParticipants.port(receiver).events())
                    .containsExactly(MailStateChanged.of(MailBox.RECEIVED, mailId, MailChangeType.DELETED));
        }

        @Test
        void poll_shouldMergeIntoTheOnlineOwnersWarehouseByAbsoluteCount_whenItsStackIsReserved() {
            final MailActor sender = world.online("Sender");
            final FakeItems.Item stack = world.store(sender, ARROW, 5);
            attachedMail(sender.characterId(), world.character("Receiver"), MailType.PLAYER);
            // Memory leads the row: the transaction writes what memory holds plus what arrives.
            world.jdbc
                    .sql("UPDATE items SET count = 3 WHERE id = ?")
                    .param(stack.id())
                    .update();
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            assertThat(world.store.itemsOf(Holder.warehouse(sender.characterId())))
                    .filteredOn(row -> row.itemTemplateId() == ARROW)
                    .singleElement()
                    .satisfies(row -> {
                        assertThat(row.itemId()).isEqualTo(stack.id());
                        assertThat(row.count()).isEqualTo(25);
                    });
            assertThat(world.items.appliedIncoming()).hasSize(1);
            assertThat(world.items.pending()).isFalse();
            assertThat(world.participants.inFlight(sender.characterId())).isFalse();
        }

        @Test
        void poll_shouldLeaveTheMailDue_whenTheOnlineOwnersStackIsPendingElsewhere() {
            final MailActor sender = world.online("Sender");
            final FakeItems.Item stack = world.store(sender, ARROW, 5);
            final UUID mailId = attachedMail(sender.characterId(), world.character("Receiver"), MailType.PLAYER);
            world.items.reserveElsewhere(stack.id());
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.transactionsOf("MAIL_EXPIRE")).isZero();
            assertThat(world.participants.inFlight(sender.characterId())).isFalse();
        }

        @Test
        void poll_shouldFreeTheOnlineOwnersStack_whenTheOwnerIsInAnotherTransaction() {
            final MailActor sender = world.online("Sender");
            world.store(sender, ARROW, 5);
            final UUID mailId = attachedMail(sender.characterId(), world.character("Receiver"), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));
            world.participants.occupy(sender.characterId());

            poll();

            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.items.pending()).isFalse();
        }

        @Test
        void poll_shouldFreeTheOnlineOwnersStack_whenTheTransactionFails() {
            final MailActor sender = world.online("Sender");
            final FakeItems.Item stack = world.store(sender, ARROW, 5);
            final UUID mailId = attachedMail(sender.characterId(), world.character("Receiver"), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));
            world.store.deleteItem(stack.id());

            poll();

            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.items.pending()).isFalse();
        }

        @Test
        void poll_shouldGiveAReturnedMailBackToItsOriginalSender_andTellThem() {
            final MailActor original = world.online("Original");
            final UUID returner = world.character("Returner");
            final UUID first = world.insert(world.mail(original.characterId(), returner)
                    .attachments(AttachmentState.RETURNED)
                    .build());
            final UUID returned = world.insert(world.mail(returner, original.characterId())
                    .returnedFromId(first)
                    .attachments(AttachmentState.ATTACHED)
                    .senderDeletedAt(MailWorld.START)
                    .build());
            world.attach(returned, SWORD, 1);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            assertThat(world.count(Holder.warehouse(original.characterId()), SWORD))
                    .isOne();
            assertThat(world.count(Holder.warehouse(returner), SWORD)).isZero();
            assertThat(FakeParticipants.port(original).events()).contains(MailDone.of(MailNotice.EXPIRED_RETURNED));
        }

        @Test
        void poll_shouldExpireOnTheNextPoll_whenTheReservationFailed() {
            final MailActor sender = world.online("Sender");
            final UUID mailId = attachedMail(sender.characterId(), world.character("Receiver"), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));
            world.items.failIncoming(new IllegalStateException("broken"));

            poll();
            final AttachmentState afterFailure = world.row(mailId).attachments();
            final boolean inFlight = world.participants.inFlight(sender.characterId());
            world.clock.advanceWall(FIRST_PAUSE);
            poll();

            assertThat(afterFailure).isEqualTo(AttachmentState.ATTACHED);
            assertThat(inFlight).isFalse();
            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.EXPIRED);
        }

        @Test
        void poll_shouldLeaveTheMailDue_whenTheWarehouseCannotHoldItsAdena() {
            final UUID sender = world.character("Sender");
            world.store.insert(
                    UUID.randomUUID(),
                    sender,
                    HolderType.WAREHOUSE.name(),
                    null,
                    FakeItems.ADENA,
                    FakeItems.ADENA_LIMIT - 10);
            final UUID mailId = world.insert(world.mail(sender, world.character("Receiver"))
                    .attachments(AttachmentState.ATTACHED)
                    .build());
            world.attach(mailId, FakeItems.ADENA, 100);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();

            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.participants.inFlight(sender)).isFalse();
        }

        @Test
        void poll_shouldTryADeferredMailAgainOnlyAfterItsPause() {
            final UUID sender = world.character("Sender");
            final UUID full = UUID.randomUUID();
            world.store.insert(
                    full, sender, HolderType.WAREHOUSE.name(), null, FakeItems.ADENA, FakeItems.ADENA_LIMIT - 10);
            final UUID mailId = world.insert(world.mail(sender, world.character("Receiver"))
                    .attachments(AttachmentState.ATTACHED)
                    .build());
            world.attach(mailId, FakeItems.ADENA, 100);
            world.clock.advanceWall(Duration.ofHours(360));
            poll();
            world.store.deleteItem(full);

            poll();
            final AttachmentState withinThePause = world.row(mailId).attachments();
            world.clock.advanceWall(FIRST_PAUSE);
            poll();

            assertThat(withinThePause).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.EXPIRED);
        }

        @Test
        void poll_shouldExpireADueMail_behindAFullBatchOfMailsThatKeepFailing() {
            final UUID stuck = world.character("Stuck");
            final UUID receiver = world.character("Receiver");
            world.store.insert(
                    UUID.randomUUID(),
                    stuck,
                    HolderType.WAREHOUSE.name(),
                    null,
                    FakeItems.ADENA,
                    FakeItems.ADENA_LIMIT - 10);
            for (int i = 0; i < MailExpiry.BATCH; i++) {
                final UUID refused = world.insert(world.mail(stuck, receiver)
                        .attachments(AttachmentState.ATTACHED)
                        .build());
                world.attach(refused, FakeItems.ADENA, 100);
            }
            world.clock.advanceWall(Duration.ofSeconds(1));
            final UUID sender = world.character("Sender");
            final UUID behind = attachedMail(sender, receiver, MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();
            final AttachmentState afterTheFullBatch = world.row(behind).attachments();
            poll();

            assertThat(afterTheFullBatch).isEqualTo(AttachmentState.ATTACHED);
            assertThat(world.row(behind).attachments()).isEqualTo(AttachmentState.EXPIRED);
            assertThat(world.count(Holder.warehouse(sender), SWORD)).isOne();
        }

        @Test
        void poll_shouldStartOneBatch_andTheRestOnTheNextPoll() {
            for (int i = 0; i <= MailExpiry.BATCH; i++) {
                final UUID mailId = world.insert(world.mail(null, null)
                        .type(MailType.SYSTEM)
                        .attachments(AttachmentState.ATTACHED)
                        .build());
                world.attach(mailId, ARROW, 1);
            }
            world.clock.advanceWall(Duration.ofHours(360));

            poll();
            final int afterOnePoll = world.transactionsOf("MAIL_EXPIRE");
            poll();

            assertThat(afterOnePoll).isEqualTo(MailExpiry.BATCH);
            assertThat(world.transactionsOf("MAIL_EXPIRE")).isEqualTo(MailExpiry.BATCH + 1);
        }

        @Test
        void poll_shouldReleaseAndEnd_whenApplyingTheCommitThrows() {
            final MailActor sender = world.online("Sender");
            world.store(sender, ARROW, 5);
            final UUID mailId = attachedMail(sender.characterId(), world.character("Receiver"), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));
            world.items.failApply(new IllegalStateException("broken"));
            final Queue<Runnable> loop = new ArrayDeque<>();
            world.participants.loop(loop::add);

            poll();

            assertThatThrownBy(() -> {
                        while (!loop.isEmpty()) {
                            loop.remove().run();
                        }
                    })
                    .hasMessage("broken");
            assertThat(world.row(mailId).attachments()).isEqualTo(AttachmentState.EXPIRED);
            assertThat(world.items.pending()).isFalse();
            assertThat(world.participants.inFlight(sender.characterId())).isFalse();
        }

        @Test
        void poll_shouldOnlyHide_whenTheMailHoldsNoAttachments() {
            final MailActor receiver = world.online("Receiver");
            final UUID settled = world.insert(world.mail(world.character("Sender"), receiver.characterId())
                    .attachments(AttachmentState.RECEIVED)
                    .build());
            world.clock.advanceWall(Duration.ofHours(361));

            poll();

            assertThat(world.row(settled).attachments()).isEqualTo(AttachmentState.RECEIVED);
            assertThat(world.row(settled).expiredAt()).isNotNull();
            assertThat(FakeParticipants.port(receiver).events())
                    .containsExactly(MailStateChanged.of(MailBox.RECEIVED, settled, MailChangeType.DELETED));
            assertThat(world.transactionsOf("MAIL_EXPIRE")).isZero();
        }

        @Test
        void poll_shouldExpireOnce_whenPolledAgain() {
            final UUID sender = world.character("Sender");
            attachedMail(sender, world.character("Receiver"), MailType.PLAYER);
            world.clock.advanceWall(Duration.ofHours(360));

            poll();
            poll();

            assertThat(world.count(Holder.warehouse(sender), ARROW)).isEqualTo(20);
            assertThat(world.transactionsOf("MAIL_EXPIRE")).isOne();
        }
    }
}
