/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.territory.model.WarDeeds;
import app.l2nx.highfive.territory.repository.CharacterTerritoryPoints;
import app.l2nx.highfive.territory.repository.TerritoryPointsTable;
import java.time.Instant;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** They are kept with the character until it takes the badges for them, or does something in a later war. */
@Component
@RequiredArgsConstructor
public class WarDeedsOfPlayers implements PlayerLifecycle {
    private final TerritoryPointsTable table;

    /** @return {@link WarDeeds#NONE} when the player has done nothing in that war, or was rewarded for it */
    public static WarDeeds of(Player player, Instant warStartedAt) {
        final WarDeeds deeds = WarDeeds.KEY.require(player);
        return warStartedAt.equals(deeds.warStartedAt()) ? deeds : WarDeeds.NONE;
    }

    /** The first deed says for which territory the character fights. */
    public static void add(Player player, Instant warStartedAt, int territoryId, UnaryOperator<WarDeeds> deed) {
        final WarDeeds before = of(player, warStartedAt);
        WarDeeds.KEY.attach(
                player,
                deed.apply(
                        before == WarDeeds.NONE
                                ? WarDeeds.builder()
                                        .warStartedAt(warStartedAt)
                                        .territoryId(territoryId)
                                        .build()
                                : before));
    }

    /** What is given for them is in the bag of the same character, so both are saved together. */
    public static void take(Player player) {
        WarDeeds.KEY.attach(player, WarDeeds.NONE);
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        WarDeeds.KEY.attach(
                player,
                saved.of(table).stream()
                        .findFirst()
                        .map(CharacterTerritoryPoints::deeds)
                        .orElse(WarDeeds.NONE));
    }
}
