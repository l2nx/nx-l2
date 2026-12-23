/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.vitality.model.Recommendation;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RecommendationTable implements PlayerTable<UUID, CharacterRecommendation> {
    private final CharacterRecommendationRepository recommendations;

    @Override
    public String name() {
        return "character_recommendations";
    }

    @Override
    public List<CharacterRecommendation> read(Collection<UUID> characterIds) {
        return recommendations.findAllById(characterIds);
    }

    @Override
    public UUID characterOf(CharacterRecommendation row) {
        return row.characterId();
    }

    @Override
    public UUID key(CharacterRecommendation row) {
        return row.characterId();
    }

    @Override
    public List<CharacterRecommendation> rows(Player player) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        return List.of(CharacterRecommendation.builder()
                .characterId(player.getCharacterId())
                .received(recommendation.getReceived())
                .leftToGive(recommendation.getLeftToGive())
                .bonusTimeLeftMs(recommendation.timeLeftMillis())
                .dailyResetOn(recommendation.getResetOn())
                .build());
    }
}
