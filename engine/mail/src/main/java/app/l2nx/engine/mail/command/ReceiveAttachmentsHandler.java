/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail.command;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.ValueOutcomeHandler;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.mail.AttachmentState;
import app.l2nx.engine.mail.MailAction;
import app.l2nx.engine.mail.MailActor;
import app.l2nx.engine.mail.MailItems;
import app.l2nx.engine.mail.MailParticipants;
import app.l2nx.engine.mail.MailRefusal;
import app.l2nx.engine.mail.MailRules;
import app.l2nx.engine.mail.MailSettings;
import app.l2nx.engine.mail.ParticipantState;
import app.l2nx.engine.mail.ReserveResult;
import app.l2nx.engine.mail.UnreadMail;
import app.l2nx.engine.mail.repository.MailAttachmentRepository;
import app.l2nx.engine.mail.repository.MailRepository;
import app.l2nx.engine.mail.repository.MailRow;
import app.l2nx.engine.mail.repository.MailWriter;
import app.l2nx.engine.mail.repository.ReceiveTransaction;
import app.l2nx.engine.mail.repository.ReplayedRows;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.engine.mail.view.MailBox;
import app.l2nx.engine.mail.view.MailChangeType;
import app.l2nx.engine.mail.view.MailDone;
import app.l2nx.engine.mail.view.MailNotice;
import app.l2nx.engine.mail.view.MailRefused;
import app.l2nx.engine.mail.view.MailStateChanged;
import app.l2nx.engine.mail.view.ReceivedMailList;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;

/**
 * A sender in the world has its adena row reserved; an offline one is paid by delta. No cash on delivery is charged
 * when the sender was deleted.
 */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReceiveAttachmentsHandler implements ContextCommandHandler<MailActor, ReceiveAttachments> {
    private final MailSettings settings;
    private final MailParticipants participants;
    private final MailItems items;
    private final BackgroundQueries queries;
    private final MailRepository mails;
    private final MailAttachmentRepository attachments;
    private final ReplayedRows replayedRows;
    private final ValueTransactionSubmitter submitter;
    private final MailWriter writer;

    @Override
    public ContextResolver<MailActor> context() {
        return participants.context();
    }

    @Override
    public void handle(MailActor actor, ReceiveAttachments command) {
        if (!settings.enabled()) {
            actor.port().emit(MailRefused.of(MailAction.RECEIVE, MailRefusal.DISABLED));
            return;
        }
        final UnreadMail unread = unread(actor, command.mailId());
        queries.run(
                () -> find(actor, command.mailId()),
                participants.loop(),
                loaded -> loaded.ifPresentOrElse(
                        mail -> receiveIfPresent(actor, mail, ScheduledRetry.pauses()), unread::missing),
                unread.failed());
    }

    private Optional<Loaded> find(MailActor actor, UUID mailId) {
        return mails.findReceived(mailId, actor.characterId())
                .map(row -> new Loaded(row, attachments.findByMail(row.id())));
    }

    private UnreadMail unread(MailActor actor, UUID mailId) {
        return UnreadMail.builder()
                .participants(participants)
                .actor(actor)
                .action(MailAction.RECEIVE)
                .mailId(mailId)
                .build();
    }

    // A receiver that left the world while the mail was read has nobody to answer and nothing reserved.
    private void receiveIfPresent(MailActor actor, Loaded mail, BackOffExecution pauses) {
        if (participants.online(actor.characterId()).filter(actor::equals).isPresent()) {
            participants.state(actor.characterHandle()).ifPresent(state -> receive(actor, state, mail, pauses));
        }
    }

    private void receive(MailActor actor, ParticipantState state, Loaded mail, BackOffExecution pauses) {
        final MailRow row = mail.row();
        final MailRefusal ruled = MailRules.refusal(settings, state, true, true);
        if (ruled != null) {
            refuse(actor, ruled);
            return;
        }
        if (!row.attached()) {
            refuse(actor, MailRefusal.ALREADY_RECEIVED);
            return;
        }
        final boolean charge = (row.codAdena() != null) && (row.senderId() != null);
        final long cod = charge ? row.codAdena() : 0;
        if (charge && participants.loading(row.senderId())) {
            retryAfterSenderLoad(actor, row.id(), pauses);
            return;
        }
        final IncomingTargets receiver;
        switch (items.incomingTargets(actor.characterHandle(), HolderType.INVENTORY, mail.snapshots(), -cod)) {
            case ReserveResult.Refused<IncomingTargets> refused -> {
                refuse(actor, refused.reason());
                return;
            }
            case ReserveResult.Reserved<IncomingTargets> reserved -> receiver = reserved.value();
        }
        final Optional<MailActor> sender = charge ? participants.online(row.senderId()) : Optional.empty();
        IncomingTargets senderTargets = null;
        if (sender.isPresent()) {
            switch (items.incomingTargets(sender.get().characterHandle(), HolderType.INVENTORY, List.of(), cod)) {
                case ReserveResult.Refused<IncomingTargets> refused -> {
                    items.release(receiver);
                    refuse(
                            actor,
                            refused.reason() == MailRefusal.ADENA_LIMIT
                                    ? MailRefusal.SENDER_ADENA_LIMIT
                                    : MailRefusal.BUSY);
                    return;
                }
                case ReserveResult.Reserved<IncomingTargets> reserved -> senderTargets = reserved.value();
            }
        }
        final ReceiveTransaction receive = ReceiveTransaction.builder()
                .writer(writer)
                .idempotencyKey(EntityIds.next())
                .mailId(row.id())
                .receiver(receiver)
                .senderId(row.senderId())
                .codAdena(row.codAdena())
                .charge(charge)
                .senderAdena(senderTargets == null ? null : senderTargets.adena())
                .build();
        submit(Claim.builder()
                .actor(actor)
                .row(row)
                .transaction(receive)
                .sender(sender)
                .senderTargets(senderTargets)
                .build());
    }

    // Cash on delivery would land in rows the sender's load is reading; retry once the sender is built.
    private void retryAfterSenderLoad(MailActor actor, UUID mailId, BackOffExecution pauses) {
        final UnreadMail unread = unread(actor, mailId);
        queries.runAfter(
                Duration.ofMillis(pauses.nextBackOff()),
                () -> find(actor, mailId),
                participants.loop(),
                loaded -> loaded.ifPresentOrElse(mail -> receiveIfPresent(actor, mail, pauses), unread::missing),
                unread.failed());
    }

    private void submit(Claim claim) {
        submitter.submit(claim.transaction(), participants.loop(), new ValueOutcomeHandler<>() {
            @Override
            public void committed(ReceiveTransaction.Received result) {
                if (result.attachments() == AttachmentState.DESTROYED) {
                    destroyed(claim);
                    return;
                }
                received(claim, result.receiverRows(), result.senderRows());
            }

            // A claim settled DESTROYED moves no item, so its ledger names nothing of the receiver.
            @Override
            public void replayed(UUID subjectId, List<ItemMovement> movements) {
                if (claim.transaction().receiver().changedItems(movements).isEmpty()) {
                    destroyed(claim);
                    return;
                }
                final List<IncomingTargets> targets = claim.senderTargets() == null
                        ? List.of(claim.transaction().receiver())
                        : List.of(claim.transaction().receiver(), claim.senderTargets());
                replayedRows.read(
                        movements,
                        targets,
                        rows -> received(claim, rows.getFirst(), rows.size() > 1 ? rows.get(1) : List.of()));
            }

            @Override
            public void refused(Enum<?> reason, String param) {
                try {
                    claim.actor()
                            .port()
                            .emit(MailRefused.builder()
                                    .action(MailAction.RECEIVE)
                                    .reason(MailRefusal.of(reason))
                                    .param(param)
                                    .build());
                } finally {
                    end(claim);
                }
            }

            @Override
            public void failed() {
                refused(MailRefusal.FAILED, null);
            }

            @Override
            public void busy() {
                release(claim);
                refuse(claim.actor(), MailRefusal.BUSY);
            }
        });
    }

    private void received(Claim claim, List<CommittedItemRow> receiverRows, List<CommittedItemRow> senderRows) {
        final MailActor actor = claim.actor();
        final MailRow row = claim.row();
        try {
            items.applyIncoming(claim.transaction().receiver(), receiverRows);
            if (claim.senderTargets() != null) {
                items.applyIncoming(claim.senderTargets(), senderRows);
            }
            actor.port().emit(MailStateChanged.of(MailBox.RECEIVED, row.id(), MailChangeType.ATTACHMENTS_TAKEN));
            actor.port().emit(MailDone.of(MailNotice.RECEIVED));
            if (claim.transaction().charge()) {
                // The client keeps the payment flag of a list it already shows and would ask for the payment again.
                queries.run(
                        () -> mails.listReceived(actor.characterId(), settings.mailboxLimit()).stream()
                                .map(MailRow::receivedSummary)
                                .toList(),
                        participants.loop(),
                        list -> actor.port().emit(new ReceivedMailList(list)));
            }
            final Optional<MailActor> told = claim.transaction().charge()
                    ? claim.sender()
                    : Optional.ofNullable(row.senderId()).flatMap(participants::online);
            told.ifPresent(online -> {
                online.port().emit(MailStateChanged.of(MailBox.SENT, row.id(), MailChangeType.ATTACHMENTS_TAKEN));
                online.port()
                        .emit(
                                claim.transaction().charge()
                                        ? MailDone.builder()
                                                .notice(MailNotice.COD_PAID)
                                                .name(actor.name())
                                                .adena(row.codAdena())
                                                .build()
                                        : MailDone.of(MailNotice.ATTACHMENTS_TAKEN, actor.name()));
            });
        } finally {
            end(claim);
        }
    }

    // Nothing arrived and nothing was paid: the sender learns nothing, and the list keeps no payment flag to refresh.
    private void destroyed(Claim claim) {
        try {
            claim.actor()
                    .port()
                    .emit(MailStateChanged.of(MailBox.RECEIVED, claim.row().id(), MailChangeType.ATTACHMENTS_TAKEN));
            claim.actor().port().emit(MailDone.of(MailNotice.ATTACHMENTS_DESTROYED));
        } finally {
            end(claim);
        }
    }

    private void end(Claim claim) {
        release(claim);
        submitter.end(claim.transaction());
    }

    private void release(Claim claim) {
        items.release(claim.transaction().receiver());
        if (claim.senderTargets() != null) {
            items.release(claim.senderTargets());
        }
    }

    private static void refuse(MailActor actor, MailRefusal reason) {
        actor.port().emit(MailRefused.of(MailAction.RECEIVE, reason));
    }

    private record Loaded(MailRow row, List<AttachmentSnapshot> snapshots) {}

    /**
     * @param sender the paid sender in the world; empty when offline or not paid
     * @param senderTargets the paid sender's reserved adena row; {@code null} unless the sender is in the world
     */
    @Builder(toBuilder = true)
    private record Claim(
            MailActor actor,
            MailRow row,
            ReceiveTransaction transaction,
            Optional<MailActor> sender,
            IncomingTargets senderTargets) {}
}
