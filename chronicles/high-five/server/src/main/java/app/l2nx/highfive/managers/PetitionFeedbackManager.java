/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.world.PetitionFeedbackRepository;
import app.l2nx.highfive.repository.world.model.PetitionFeedback;
import org.springframework.stereotype.Component;

/**
 * Stores the rating a player gives the GM who answered the player's last petition. Written off the loop; nothing reads
 * the row back, so a failure is only logged.
 */
@Component
@SingleWriter
public class PetitionFeedbackManager {
    private static PetitionFeedbackManager instance;

    private final PetitionFeedbackRepository feedbackRepository;
    private final BackgroundQueries queries;

    public PetitionFeedbackManager(PetitionFeedbackRepository feedbackRepository, BackgroundQueries queries) {
        this.feedbackRepository = feedbackRepository;
        this.queries = queries;
        instance = this;
    }

    public void save(PetitionFeedback feedback) {
        WorldPartition.assertOwner();
        queries.run(
                () -> {
                    feedbackRepository.insert(feedback);
                    return feedback;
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
