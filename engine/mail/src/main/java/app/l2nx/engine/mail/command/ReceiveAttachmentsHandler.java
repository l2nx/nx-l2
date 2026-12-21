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
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;

/**
 * A sender in the world has its adena row reserved; an offline one is paid by delta. No cash on delivery is charged
 * when the sender was deleted.
 */
@Slf4j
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
        queries.run(
                () -> mails.findReceived(command.mailId(), actor.characterId())
                        .map(row -> new Loaded(row, attachments.findByMail(row.id()))),
                participants.loop(),
                loaded -> loaded.ifPresentOrElse(
                        mail -> receiveIfPresent(actor, mail, ScheduledRetry.pauses()),
                        () -> log.debug(
                                "{} asked for the attachments of mail {} that is not in its box",
                                actor.name(),
                                command.mailId())));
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
        final Claim claim = Claim.builder()
                .actor(actor)
                .row(row)
                .charge(charge)
                .receiver(receiver)
                .sender(sender)
                .senderTargets(senderTargets)
                .build();
        if (!begin(claim)) {
            release(claim);
            refuse(actor, MailRefusal.BUSY);
            return;
        }
        submit(claim);
    }

    // Cash on delivery would land in rows the sender's load is reading; retry once the sender is built.
    private void retryAfterSenderLoad(MailActor actor, UUID mailId, BackOffExecution pauses) {
        queries.runAfter(
                Duration.ofMillis(pauses.nextBackOff()),
                () -> mails.findReceived(mailId, actor.characterId())
                        .map(row -> new Loaded(row, attachments.findByMail(row.id()))),
                participants.loop(),
                loaded -> loaded.ifPresent(mail -> receiveIfPresent(actor, mail, pauses)));
    }

    // The receiver and a paid sender, or neither.
    private boolean begin(Claim claim) {
        if (!participants.beginTransaction(claim.actor().characterId())) {
            return false;
        }
        if (claim.charge() && !participants.beginTransaction(claim.row().senderId())) {
            participants.endTransaction(claim.actor().characterId());
            return false;
        }
        return true;
    }

    private void submit(Claim claim) {
        final ReceiveTransaction receive = ReceiveTransaction.builder()
                .writer(writer)
                .idempotencyKey(EntityIds.next())
                .mailId(claim.row().id())
                .receiver(claim.receiver())
                .senderId(claim.row().senderId())
                .codAdena(claim.row().codAdena())
                .charge(claim.charge())
                .senderAdena(
                        claim.senderTargets() == null
                                ? null
                                : claim.senderTargets().adena())
                .build();
        submitter.submit(receive, participants.loop(), new ValueOutcomeHandler<>() {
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
                if (claim.receiver().changedItems(movements).isEmpty()) {
                    destroyed(claim);
                    return;
                }
                final List<IncomingTargets> targets = claim.senderTargets() == null
                        ? List.of(claim.receiver())
                        : List.of(claim.receiver(), claim.senderTargets());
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
        });
    }

    private void received(Claim claim, List<CommittedItemRow> receiverRows, List<CommittedItemRow> senderRows) {
        final MailActor actor = claim.actor();
        final MailRow row = claim.row();
        try {
            items.applyIncoming(claim.receiver(), receiverRows);
            if (claim.senderTargets() != null) {
                items.applyIncoming(claim.senderTargets(), senderRows);
            }
            actor.port().emit(MailStateChanged.of(MailBox.RECEIVED, row.id(), MailChangeType.ATTACHMENTS_TAKEN));
            actor.port().emit(MailDone.of(MailNotice.RECEIVED));
            if (claim.charge()) {
                // The client keeps the payment flag of a list it already shows and would ask for the payment again.
                queries.run(
                        () -> mails.listReceived(actor.characterId(), settings.mailboxLimit()).stream()
                                .map(MailRow::receivedSummary)
                                .toList(),
                        participants.loop(),
                        list -> actor.port().emit(new ReceivedMailList(list)));
            }
            final Optional<MailActor> told = claim.charge()
                    ? claim.sender()
                    : Optional.ofNullable(row.senderId()).flatMap(participants::online);
            told.ifPresent(online -> {
                online.port().emit(MailStateChanged.of(MailBox.SENT, row.id(), MailChangeType.ATTACHMENTS_TAKEN));
                online.port()
                        .emit(
                                claim.charge()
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
        participants.endTransaction(claim.actor().characterId());
        if (claim.charge()) {
            participants.endTransaction(claim.row().senderId());
        }
    }

    private void release(Claim claim) {
        items.release(claim.receiver());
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
            boolean charge,
            IncomingTargets receiver,
            Optional<MailActor> sender,
            IncomingTargets senderTargets) {}
}
