/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.petition.repository.PetitionFeedbackRepository;
import app.l2nx.highfive.petition.repository.PetitionFeedbackRow;
import app.l2nx.highfive.repository.world.model.PetitionFeedback;
import org.springframework.stereotype.Component;

/**
 * Stores the rating a player gives the GM who answered the player's last petition. Written off the loop until it
 * commits; nothing reads the row back.
 */
@Component
@SingleWriter
public class PetitionFeedbackManager {
    private static PetitionFeedbackManager instance;

    private final PetitionFeedbackRepository feedbackRepository;
    private final BackgroundQueries queries;
    private final IdManager ids;

    public PetitionFeedbackManager(
            PetitionFeedbackRepository feedbackRepository, BackgroundQueries queries, IdManager ids) {
        this.feedbackRepository = feedbackRepository;
        this.queries = queries;
        this.ids = ids;
        instance = this;
    }

    /** The row is fixed here, so a retry stores the characters the handles name now, whatever they name by then. */
    public void save(PetitionFeedback feedback) {
        WorldPartition.assertOwner();
        final PetitionFeedbackRow row = PetitionFeedbackRow.builder()
                .id(EntityIds.next())
                .characterId(ids.findId(feedback.objectId()).orElseThrow())
                // A GM character without an id is gone; its feedback stays, as the foreign key keeps it.
                .gmCharacterId(ids.findId(feedback.gmObjectId()).orElse(null))
                .rating(feedback.rating())
                .message(feedback.message())
                .createdAt(feedback.createdAt())
                .build();
        queries.runUntilCommitted(
                "Petition feedback " + row.id(),
                () -> {
                    feedbackRepository.insert(row);
                    return row;
                },
                WorldPartition::offer,
                saved -> {});
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static PetitionFeedbackManager getInstance() {
        WorldPartition.assertOwner();
        final PetitionFeedbackManager current = instance;
        if (current == null) {
            throw new IllegalStateException("PetitionFeedbackManager is used before the Spring context created it.");
        }
        return current;
    }
}
