/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail.command;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.ValueOutcomeHandler;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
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
import app.l2nx.engine.mail.repository.CancelTransaction;
import app.l2nx.engine.mail.repository.MailAttachmentRepository;
import app.l2nx.engine.mail.repository.MailRepository;
import app.l2nx.engine.mail.repository.MailRow;
import app.l2nx.engine.mail.repository.MailWriter;
import app.l2nx.engine.mail.repository.ReplayedRows;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.engine.mail.view.MailBox;
import app.l2nx.engine.mail.view.MailChangeType;
import app.l2nx.engine.mail.view.MailDone;
import app.l2nx.engine.mail.view.MailNotice;
import app.l2nx.engine.mail.view.MailRefused;
import app.l2nx.engine.mail.view.MailStateChanged;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CancelMailHandler implements ContextCommandHandler<MailActor, CancelMail> {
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
    public void handle(MailActor actor, CancelMail command) {
        if (!settings.enabled()) {
            actor.port().emit(MailRefused.of(MailAction.CANCEL, MailRefusal.DISABLED));
            return;
        }
        final UnreadMail unread = UnreadMail.builder()
                .participants(participants)
                .actor(actor)
                .action(MailAction.CANCEL)
                .mailId(command.mailId())
                .build();
        queries.run(
                () -> mails.findSent(command.mailId(), actor.characterId())
                        .map(row -> new Loaded(row, attachments.findByMail(row.id()))),
                participants.loop(),
                loaded -> loaded.ifPresentOrElse(mail -> cancelIfPresent(actor, mail), unread::missing),
                unread.failed());
    }

    // A sender that left the world while the mail was read has nobody to answer and nothing reserved.
    private void cancelIfPresent(MailActor actor, Loaded mail) {
        if (participants.online(actor.characterId()).filter(actor::equals).isPresent()) {
            participants.state(actor.characterHandle()).ifPresent(state -> cancel(actor, state, mail));
        }
    }

    private void cancel(MailActor actor, ParticipantState state, Loaded mail) {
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
        switch (items.incomingTargets(actor.characterHandle(), HolderType.INVENTORY, mail.snapshots(), 0)) {
            case ReserveResult.Refused<IncomingTargets> refused -> refuse(actor, refused.reason());
            case ReserveResult.Reserved<IncomingTargets> reserved -> submit(actor, row, reserved.value());
        }
    }

    private void submit(MailActor actor, MailRow row, IncomingTargets sender) {
        final CancelTransaction cancel = CancelTransaction.builder()
                .writer(writer)
                .idempotencyKey(EntityIds.next())
                .mailId(row.id())
                .sender(sender)
                .build();
        submitter.submit(cancel, participants.loop(), new ValueOutcomeHandler<>() {
            @Override
            public void committed(List<CommittedItemRow> rows) {
                cancelled(actor, row, cancel, rows);
            }

            @Override
            public void replayed(UUID subjectId, List<ItemMovement> movements) {
                replayedRows.read(movements, List.of(sender), rows -> cancelled(actor, row, cancel, rows.getFirst()));
            }

            @Override
            public void refused(Enum<?> reason, String param) {
                try {
                    actor.port()
                            .emit(MailRefused.builder()
                                    .action(MailAction.CANCEL)
                                    .reason(MailRefusal.of(reason))
                                    .param(param)
                                    .build());
                } finally {
                    end(cancel);
                }
            }

            @Override
            public void failed() {
                refused(MailRefusal.FAILED, null);
            }

            @Override
            public void busy() {
                items.release(sender);
                refuse(actor, MailRefusal.BUSY);
            }
        });
    }

    private void cancelled(MailActor actor, MailRow row, CancelTransaction cancel, List<CommittedItemRow> rows) {
        try {
            items.applyIncoming(cancel.sender(), rows);
            actor.port().emit(MailStateChanged.of(MailBox.SENT, row.id(), MailChangeType.ATTACHMENTS_TAKEN));
            actor.port().emit(MailDone.of(MailNotice.CANCELLED));
            if (row.receiverId() != null) {
                participants.online(row.receiverId()).ifPresent(receiver -> {
                    receiver.port().emit(MailStateChanged.of(MailBox.RECEIVED, row.id(), MailChangeType.DELETED));
                    receiver.port().emit(MailDone.of(MailNotice.CANCELLED_BY_SENDER, actor.name()));
                });
            }
        } finally {
            end(cancel);
        }
    }

    private void end(CancelTransaction cancel) {
        items.release(cancel.sender());
        submitter.end(cancel);
    }

    private static void refuse(MailActor actor, MailRefusal reason) {
        actor.port().emit(MailRefused.of(MailAction.CANCEL, reason));
    }

    private record Loaded(MailRow row, List<AttachmentSnapshot> snapshots) {}
}
