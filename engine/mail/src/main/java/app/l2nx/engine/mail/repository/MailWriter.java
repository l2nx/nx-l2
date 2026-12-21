/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail.repository;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.value.ValueContext;
import app.l2nx.engine.core.persistence.value.ValueRefusal;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.mail.AttachmentState;
import app.l2nx.engine.mail.MailItemStore;
import app.l2nx.engine.mail.MailRefusal;
import app.l2nx.engine.mail.MailSettings;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What the module's value transactions write through; only they reach into it, from the runner's database
 * transaction, so nothing here touches a game object.
 */
@Component
@RequiredArgsConstructor
public final class MailWriter {
    final MailSettings settings;
    final MailRepository mails;
    final MailAttachmentRepository attachments;
    final MailItemStore store;

    ReturnTransaction.Returned returnToSender(ValueContext context, UUID mailId, UUID receiverId) throws ValueRefusal {
        final Instant now = context.now();
        final MailRow original = mails.settleReturned(mailId, receiverId, now)
                .orElseThrow(() -> new ValueRefusal(MailRefusal.NOT_RETURNABLE));
        final UUID returnedId = EntityIds.next();
        mails.insert(MailRow.builder()
                .id(returnedId)
                .type(original.type())
                .senderId(original.receiverId())
                .senderName(original.receiverName())
                .receiverId(original.senderId())
                .receiverName(original.senderName())
                .subject(original.subject())
                .body(original.body())
                .attachments(AttachmentState.ATTACHED)
                .returnedFromId(original.id())
                .sentAt(now)
                .expiresAt(now.plus(settings.expiry()))
                .senderDeletedAt(now)
                .build());
        attachments.copy(original.id(), returnedId);
        context.recordAll(store.toMailOf(original.id(), returnedId));
        return ReturnTransaction.Returned.builder()
                .mailId(returnedId)
                .senderId(original.senderId())
                .build();
    }

    /**
     * The store writes an online row's absolute count from its state, so a second write to the adena row in the same
     * transaction must start from the count the first one left.
     */
    static ItemRowState afterAdenaChange(ItemRowState row, ItemRowState adena, long delta) {
        return row.itemId().equals(adena.itemId()) ? row.withCount(row.count() + delta) : row;
    }

    void destroy(ValueContext context, UUID mailId, AttachmentState from) throws ValueRefusal {
        if (!mails.destroy(mailId, from, context.now())) {
            throw new ValueRefusal(MailRefusal.FAILED);
        }
        context.recordAll(store.destroyInMail(mailId));
    }
}
