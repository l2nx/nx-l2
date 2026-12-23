/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.mail.MailType;
import app.l2nx.engine.mail.NewItem;
import app.l2nx.engine.mail.SystemMail;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/** Adena that was taken from one and is owed to a character who is away or cannot hold it. */
@Slf4j
public final class AdenaByMail {
    private static final int RETRY_SECONDS = 60;

    private AdenaByMail() {}

    /**
     * Not before the payer is saved: a crash would bring the adena back next to its mail.
     *
     * @param payer the aggregate the adena was taken from
     */
    public static void sendOnceSaved(UUID payer, int receiverHandle, long count, String subject, String body) {
        final Optional<UUID> receiver = IdManager.getInstance().findId(receiverHandle);
        if (receiver.isEmpty()) {
            log.error("{} adena are lost, their receiver {} is unknown: {}", count, receiverHandle, subject);
            return;
        }
        // Between the save and the mail it is nowhere else, should the server die there.
        log.info("{} adena of {} go to character {} by mail: {}", count, payer, receiver.get(), subject);
        final SystemMail mail = SystemMail.builder()
                .receiverId(receiver.get())
                .type(MailType.SYSTEM)
                .subject(subject)
                .body(body)
                .items(List.of(NewItem.builder()
                        .itemTemplateId(Inventory.ADENA_ID)
                        .count(count)
                        .build()))
                .idempotencyKey(EntityIds.next())
                .build();
        WorldPartition.loop().execute(() -> sendOnceSaved(payer, mail));
    }

    private static void sendOnceSaved(UUID payer, SystemMail mail) {
        // Whoever has left meanwhile is saved.
        if (WorldPartition.writeBehind().find(payer).isEmpty()) {
            send(mail);
            return;
        }
        WorldPartition.writeBehind().save(payer, CommitMode.SYNCHRONOUS, outcome -> {
            switch (outcome) {
                case SaveOutcome.Committed _ -> send(mail);
                case SaveOutcome.Failed _ -> later(() -> sendOnceSaved(payer, mail));
            }
        });
    }

    private static void send(SystemMail mail) {
        WorldMail.getInstance().sendSystem(mail, outcome -> {
            switch (outcome.result()) {
                case SENT -> {}
                case REFUSED -> log.error("{} are lost, the mail is refused: {}", mail, outcome);
                case FAILED -> later(() -> send(mail));
            }
        });
    }

    private static void later(Runnable again) {
        WorldPartition.loop().schedule(again, RETRY_SECONDS, TimeUnit.SECONDS);
    }
}
