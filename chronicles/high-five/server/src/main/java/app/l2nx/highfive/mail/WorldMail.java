/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.value.ValueOutcomeHandler;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.mail.MailService;
import app.l2nx.engine.mail.MailSettings;
import app.l2nx.engine.mail.SystemMail;
import app.l2nx.engine.mail.SystemMailOutcome;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mail.repository.ItemTemplatePurge;
import app.l2nx.highfive.mail.repository.MailItemRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

/** Postbox for the legacy world code: every answer is delivered on the world loop. */
@Slf4j
@Component
public class WorldMail {
    private static final String CHARACTER_DELETED = "CHARACTER_DELETED";

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static WorldMail instance;

    private final MailService mailService;
    private final MailSettings settings;
    private final WorldMailParticipants participants;
    private final ValueTransactionSubmitter submitter;
    private final MailItemRepository mailItems;
    private final TaskScheduler scheduler;

    WorldMail(
            MailService mailService,
            MailSettings settings,
            WorldMailParticipants participants,
            ValueTransactionSubmitter submitter,
            MailItemRepository mailItems,
            TaskScheduler scheduler) {
        this.mailService = mailService;
        this.settings = settings;
        this.participants = participants;
        this.submitter = submitter;
        this.mailItems = mailItems;
        this.scheduler = scheduler;
        instance = this;
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public void sendSystem(SystemMail mail, Consumer<SystemMailOutcome> outcome) {
        mailService.sendSystem(mail, participants.loop(), outcome);
    }

    public void onWorldEntered(Player player) {
        mailService.onWorldEntered(participants.actor(player));
    }

    /** The answer is dropped when the character left the world meanwhile. */
    public void hasAttached(Player player, int[] itemTemplateIds, Consumer<Boolean> result) {
        final int handle = player.getObjectId();
        final IntOpenHashSet templates = new IntOpenHashSet(itemTemplateIds);
        mailService.hasAttached(player.getCharacterId(), templates, participants.loop(), attached -> {
            if (World.getPlayer(handle) == player) {
                result.accept(attached);
            }
        });
    }

    /**
     * Attempts for one character share an idempotency key: a retry settles once, a repeat after the commit answers
     * {@code true} again. {@code done} gets {@code true} once the mail is settled and the character's row may go.
     */
    public void onCharacterDeleted(UUID characterId, Consumer<Boolean> done) {
        mailService.onCharacterDeleted(characterId, deletionKey(characterId), participants.loop(), done);
    }

    /** As {@link #purgeItemTemplates(Collection, Runnable)}, with nothing to do after it. */
    public void purgeItemTemplates(Collection<Integer> itemTemplateIds) {
        purgeItemTemplates(itemTemplateIds, () -> {});
    }

    /**
     * Destroys every mailed item of the templates through the value ledger; the caller does not wait. A failed purge is
     * resubmitted with its key until it commits.
     *
     * @param purged runs on the loop once no mail has any of them
     */
    public void purgeItemTemplates(Collection<Integer> itemTemplateIds, Runnable purged) {
        final ItemTemplatePurge purge = ItemTemplatePurge.builder()
                .idempotencyKey(EntityIds.next())
                .itemTemplateIds(List.copyOf(itemTemplateIds))
                .items(mailItems)
                .build();
        submit(
                purge,
                purged,
                new ScheduledRetry(scheduler, "Purge of item templates " + purge.itemTemplateIds() + " from mails"));
    }

    private void submit(ItemTemplatePurge purge, Runnable purged, ScheduledRetry retry) {
        submitter.submit(purge, participants.loop(), new ValueOutcomeHandler<>() {
            @Override
            public void committed(Integer items) {
                log.info("Purged {} items of templates {} from mails", items, purge.itemTemplateIds());
                purged.run();
            }

            @Override
            public void replayed(UUID subjectId, List<ItemMovement> movements) {
                log.info("Purge of templates {} from mails was committed before", purge.itemTemplateIds());
                purged.run();
            }

            @Override
            public void refused(Enum<?> reason, String param) {
                log.error("Purge of templates {} from mails refused: {} {}", purge.itemTemplateIds(), reason, param);
            }

            @Override
            public void failed() {
                retry.again(() -> submit(purge, purged, retry), null);
            }

            @Override
            public void busy() {
                failed();
            }
        });
    }

    static UUID deletionKey(UUID characterId) {
        return UuidCreator.getNameBasedSha1(characterId, CHARACTER_DELETED);
    }

    // TODO: inject the bean into callers' constructors when the legacy world code moves to Spring (#41).
    public static WorldMail getInstance() {
        final WorldMail current = instance;
        if (current == null) {
            throw new IllegalStateException("WorldMail is used before the Spring context created it.");
        }
        return current;
    }
}
