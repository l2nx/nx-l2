/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.territory.model.WarPoints;
import app.l2nx.highfive.territory.model.WarPoints.WarPointsBuilder;
import app.l2nx.highfive.territory.repository.CharacterTerritoryPoints;
import app.l2nx.highfive.territory.repository.TerritoryPointsTable;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** They are kept with the character until it takes the badges for them, or does something in a later war. */
@Component
@RequiredArgsConstructor
public class WarPointsOfPlayers implements PlayerLifecycle {
    private static final int FEWEST_MINUTES = 10;

    private final TerritoryPointsTable table;

    /** The first point says for which territory the character fights. */
    public static void add(Player player, Instant warStartedAt, int territoryId, WarPoint point) {
        final WarPoints stored = of(player, warStartedAt);
        final WarPoints before = stored == WarPoints.NONE
                ? WarPoints.builder()
                        .warStartedAt(warStartedAt)
                        .territoryId(territoryId)
                        .build()
                : stored;
        final WarPointsBuilder now = before.toBuilder();
        switch (point) {
            case PLAYER_KILL -> now.playerKills(before.playerKills() + 1);
            case QUEST -> now.quests(before.quests() + 1);
            case NPC_KILL -> now.npcKills(before.npcKills() + 1);
            case CATAPULT_KILL -> now.catapultKills(before.catapultKills() + 1);
            case WARD -> now.wards(before.wards() + 1);
            case MINUTE_IN_THE_GAME -> now.minutes(before.minutes() + 1);
        }
        WarPoints.KEY.attach(player, now.build());
    }

    /** @return 0 when the player has done nothing in that war, or was rewarded for it */
    public static int territoryOf(Player player, Instant warStartedAt) {
        return of(player, warStartedAt).territoryId();
    }

    /** What the player alone has earned; who was in the war for less than ten minutes gets nothing. */
    public static int badgesOf(Player player, Instant warStartedAt) {
        final WarPoints points = of(player, warStartedAt);
        if (points.minutes() < FEWEST_MINUTES) {
            return 0;
        }
        return Math.min(points.minutes() / 10, 7)
                + points.quests() * 7
                + badgesForPlayers(points.playerKills())
                + points.npcKills()
                + points.catapultKills() * 2
                + (points.wards() > 0 ? 5 : 0);
    }

    private static int badgesForPlayers(int kills) {
        if (kills < 50) {
            return kills / 10;
        }
        return kills < 120 ? 5 + (kills - 50) / 14 : 10;
    }

    /** For a GM who looks why somebody gets what they get. */
    public static String describe(Player player, Instant warStartedAt) {
        return of(player, warStartedAt).toString();
    }

    private static WarPoints of(Player player, Instant warStartedAt) {
        final WarPoints points = WarPoints.KEY.require(player);
        return warStartedAt.equals(points.warStartedAt()) ? points : WarPoints.NONE;
    }

    /** What is given for them is in the bag of the same character, so both are saved together. */
    public static void take(Player player) {
        WarPoints.KEY.attach(player, WarPoints.NONE);
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        WarPoints.KEY.attach(
                player,
                saved.of(table).stream()
                        .findFirst()
                        .map(CharacterTerritoryPoints::points)
                        .orElse(WarPoints.NONE));
    }
}
