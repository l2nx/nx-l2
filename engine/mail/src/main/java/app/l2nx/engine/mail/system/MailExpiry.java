/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail.system;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.value.ValueOutcomeHandler;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.ValueTransactionType;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.mail.MailActor;
import app.l2nx.engine.mail.MailItems;
import app.l2nx.engine.mail.MailParticipants;
import app.l2nx.engine.mail.MailSettings;
import app.l2nx.engine.mail.ReserveResult;
import app.l2nx.engine.mail.repository.ExpireTransaction;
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
import app.l2nx.engine.mail.view.MailStateChanged;
import com.github.f4b6a3.uuid.UuidCreator;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;

/**
 * Attachments of due mail go to the owner's warehouse, destroyed when the owner is gone. Runs even when the postbox is
 * disabled, so no mail keeps its items forever. A mail that fails is deferred in memory with {@link ScheduledRetry}
 * backoff and the cursor moves past it; a restart forgets the deferrals.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MailExpiry implements SmartLifecycle {
    static final int BATCH = 200;
    // Each expiry of an online owner compares the whole character with its saved rows: a batch in one task stalls the
    // loop.
    private static final Duration BETWEEN_STARTS = Duration.ofMillis(50);

    private final MailSettings settings;
    private final TaskScheduler scheduler;
    private final GameClock clock;
    private final MailRepository mails;
    private final MailAttachmentRepository attachments;
    private final MailParticipants participants;
    private final MailItems items;
    private final ReplayedRows replayedRows;
    private final ValueTransactionSubmitter submitter;
    private final MailWriter writer;
    // Loop only. A later poll that selects an in-flight mail again skips it.
    private final Set<UUID> expiring = new HashSet<>();
    // Loop only.
    private final Map<UUID, Deferral> deferred = new HashMap<>();
    // Polls only (they never overlap). Mails due in this walk from the oldest.
    private final Set<UUID> walked = new HashSet<>();
    // Polls only. Last mail of the previous batch; null starts from the oldest.
    private MailRow cursor;
    private volatile ScheduledFuture<?> task;

    @Override
    public void start() {
        task = scheduler.scheduleWithFixedDelay(this::poll, settings.expiryPoll());
    }

    @Override
    public void stop() {
        final ScheduledFuture<?> scheduled = task;
        if (scheduled != null) {
            scheduled.cancel(false);
            task = null;
        }
    }

    @Override
    public boolean isRunning() {
        return task != null;
    }

    /** Runs on the scheduler, never on a loop. */
    public void poll() {
        try {
            final Instant now = clock.wallClock().instant();
            final List<MailRow> hidden = mails.expireWithoutAttachments(now, BATCH);
            if (!hidden.isEmpty()) {
                participants.loop().execute(() -> hidden.forEach(this::notifyHidden));
            }
            final List<MailRow> batch = mails.findDueAttached(now, cursor, BATCH);
            if (!batch.isEmpty()) {
                final List<UUID> ids = batch.stream().map(MailRow::id).toList();
                final Map<UUID, List<AttachmentSnapshot>> snapshots = attachments.findByMails(ids);
                Instant start = scheduler.getClock().instant();
                for (MailRow mail : batch) {
                    final Runnable expiry = () -> expire(mail, snapshots.getOrDefault(mail.id(), List.of()));
                    scheduler.schedule(() -> participants.loop().execute(expiry), start);
                    start = start.plus(BETWEEN_STARTS);
                }
                walked.addAll(ids);
            }
            if (batch.size() == BATCH) {
                cursor = batch.getLast();
                return;
            }
            cursor = null;
            // A deferred mail settled another way is due no more.
            final Set<UUID> due = Set.copyOf(walked);
            walked.clear();
            participants.loop().execute(() -> deferred.keySet().retainAll(due));
        } catch (RuntimeException e) {
            log.error("Mail expiry poll failed", e);
        }
    }

    // The owner stays in flight until the outcome, so its world entry cannot load the rows halfway.
    private void expire(MailRow mail, List<AttachmentSnapshot> snapshots) {
        final Deferral deferral = deferred.get(mail.id());
        if ((deferral != null) && clock.wallClock().instant().isBefore(deferral.retryAt())) {
            return;
        }
        if (!expiring.add(mail.id())) {
            return;
        }
        final UUID owner = mail.expiryOwner();
        if ((owner != null) && participants.loading(owner)) {
            log.debug("Expiry of mail {} deferred: its owner {} is loading", mail.id(), owner);
            notExpired(mail.id());
            return;
        }
        final Optional<MailActor> online;
        final IncomingTargets warehouse;
        try {
            online = owner == null ? Optional.empty() : participants.online(owner);
            warehouse = online.isEmpty() ? null : reserveWarehouse(online.get(), snapshots);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Expiry of mail {} not started", mail.id(), e);
            notExpired(mail.id());
            return;
        }
        if (online.isPresent() && (warehouse == null)) {
            log.debug("Expiry of mail {} deferred: a stack of the warehouse of {} is held", mail.id(), owner);
            notExpired(mail.id());
            return;
        }
        submit(mail, owner, online, warehouse);
    }

    /** @return {@code null} when another transaction holds a stack of the warehouse */
    private IncomingTargets reserveWarehouse(MailActor owner, List<AttachmentSnapshot> snapshots) {
        return switch (items.incomingTargets(owner.characterHandle(), HolderType.WAREHOUSE, snapshots, 0)) {
            case ReserveResult.Refused<IncomingTargets> refused -> null;
            case ReserveResult.Reserved<IncomingTargets> targets -> targets.value();
        };
    }

    private void submit(MailRow mail, UUID owner, Optional<MailActor> online, IncomingTargets warehouse) {
        // A key per mail: a mail selected again after a lost outcome replays instead of expiring twice.
        final ExpireTransaction expire = ExpireTransaction.builder()
                .writer(writer)
                .idempotencyKey(UuidCreator.getNameBasedSha1(mail.id(), ValueTransactionType.MAIL_EXPIRE.name()))
                .mailId(mail.id())
                .ownerId(owner)
                .warehouse(warehouse)
                .build();
        submitter.submit(expire, participants.loop(), new ValueOutcomeHandler<>() {
            @Override
            public void committed(ExpireTransaction.Expired result) {
                expired(mail, expire, online, result.rows());
            }

            @Override
            public void replayed(UUID subjectId, List<ItemMovement> movements) {
                if (warehouse == null) {
                    expired(mail, expire, online, List.of());
                    return;
                }
                replayedRows.read(
                        movements, List.of(warehouse), rows -> expired(mail, expire, online, rows.getFirst()));
            }

            @Override
            public void refused(Enum<?> reason, String param) {
                log.debug("Expiry of mail {} refused: {}", mail.id(), reason);
                failed();
            }

            // The runner logged the failure with its cause.
            @Override
            public void failed() {
                release(warehouse);
                submitter.end(expire);
                notExpired(mail.id());
            }

            @Override
            public void busy() {
                log.debug("Expiry of mail {} deferred: its owner {} is in another write", mail.id(), owner);
                release(warehouse);
                notExpired(mail.id());
            }
        });
    }

    private void expired(
            MailRow mail, ExpireTransaction expire, Optional<MailActor> online, List<CommittedItemRow> rows) {
        final IncomingTargets warehouse = expire.warehouse();
        final UUID owner = expire.ownerId();
        try {
            if (warehouse != null) {
                items.applyIncoming(warehouse, rows);
            }
            notifyHidden(mail);
            // The attachments went back to the one they came from, not on to the receiver of a system mail.
            if ((owner != null) && owner.equals(mail.originatorId())) {
                online.ifPresent(actor -> actor.port().emit(MailDone.of(MailNotice.EXPIRED_RETURNED)));
            }
        } finally {
            release(warehouse);
            deferred.remove(mail.id());
            expiring.remove(mail.id());
            submitter.end(expire);
        }
    }

    private void notExpired(UUID mailId) {
        expiring.remove(mailId);
        defer(mailId);
    }

    private void defer(UUID mailId) {
        final Deferral earlier = deferred.get(mailId);
        final BackOffExecution pauses = earlier == null ? ScheduledRetry.pauses() : earlier.pauses();
        deferred.put(
                mailId,
                Deferral.builder()
                        .pauses(pauses)
                        .retryAt(clock.wallClock().instant().plusMillis(pauses.nextBackOff()))
                        .build());
    }

    private void release(IncomingTargets warehouse) {
        if (warehouse != null) {
            items.release(warehouse);
        }
    }

    private void notifyHidden(MailRow mail) {
        notify(mail.receiverId(), MailBox.RECEIVED, mail.id());
        notify(mail.senderId(), MailBox.SENT, mail.id());
    }

    private void notify(UUID characterId, MailBox box, UUID mailId) {
        if (characterId == null) {
            return;
        }
        participants
                .online(characterId)
                .ifPresent(actor -> actor.port().emit(MailStateChanged.of(box, mailId, MailChangeType.DELETED)));
    }

    @Builder(toBuilder = true)
    private record Deferral(BackOffExecution pauses, Instant retryAt) {}
}
