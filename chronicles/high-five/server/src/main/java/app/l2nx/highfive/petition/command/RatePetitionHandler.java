/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.petition.PetitionFeedbackManager;
import app.l2nx.highfive.petition.PetitionRatings;
import app.l2nx.highfive.repository.world.model.PetitionFeedback;
import app.l2nx.highfive.session.GameContexts;
import java.time.Instant;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
class RatePetitionHandler implements ContextCommandHandler<Player, RatePetition> {
    private static final int BEST = 4;
    /** As long as a petition may be. */
    private static final int MAX_LENGTH = 255;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, RatePetition command) {
        final Integer gameMasterId = PetitionRatings.whomToRate(player);
        if ((gameMasterId == null) || (command.rating() < 0) || (command.rating() > BEST)) {
            return;
        }
        PetitionFeedbackManager.getInstance()
                .save(PetitionFeedback.builder()
                        .objectId(player.getObjectId())
                        .gmObjectId(gameMasterId)
                        .rating(command.rating())
                        .message(StringUtils.truncate(command.comment(), MAX_LENGTH))
                        .createdAt(Instant.ofEpochMilli(ClockBridge.wallMillis()))
                        .build());
        PetitionRatings.rated(player);
    }
}
