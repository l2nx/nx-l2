/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.territory.model.WarDeeds;
import app.l2nx.highfive.territory.model.WarDeeds.WarDeedsBuilder;
import app.l2nx.highfive.territory.repository.CharacterTerritoryPoints;
import app.l2nx.highfive.territory.repository.TerritoryPointsTable;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** They are kept with the character until it takes the badges for them, or does something in a later war. */
@Component
@RequiredArgsConstructor
public class WarDeedsOfPlayers implements PlayerLifecycle {
    private static final int FEWEST_MINUTES = 10;

    private final TerritoryPointsTable table;

    /** The first deed says for which territory the character fights. */
    public static void add(Player player, Instant warStartedAt, int territoryId, WarDeed deed) {
        final WarDeeds stored = of(player, warStartedAt);
        final WarDeeds before = stored == WarDeeds.NONE
                ? WarDeeds.builder()
                        .warStartedAt(warStartedAt)
                        .territoryId(territoryId)
                        .build()
                : stored;
        final WarDeedsBuilder now = before.toBuilder();
        switch (deed) {
            case PLAYER_KILL -> now.playerKills(before.playerKills() + 1);
            case QUEST -> now.quests(before.quests() + 1);
            case NPC_KILL -> now.npcKills(before.npcKills() + 1);
            case CATAPULT_KILL -> now.catapultKills(before.catapultKills() + 1);
            case WARD -> now.wards(before.wards() + 1);
            case MINUTE_IN_THE_GAME -> now.minutes(before.minutes() + 1);
        }
        WarDeeds.KEY.attach(player, now.build());
    }

    /** @return 0 when the player has done nothing in that war, or was rewarded for it */
    public static int territoryOf(Player player, Instant warStartedAt) {
        return of(player, warStartedAt).territoryId();
    }

    /** What the player alone has earned; who was in the war for less than ten minutes gets nothing. */
    public static int badgesOf(Player player, Instant warStartedAt) {
        final WarDeeds deeds = of(player, warStartedAt);
        if (deeds.minutes() < FEWEST_MINUTES) {
            return 0;
        }
        return Math.min(deeds.minutes() / 10, 7)
                + deeds.quests() * 7
                + badgesForPlayers(deeds.playerKills())
                + deeds.npcKills()
                + deeds.catapultKills() * 2
                + (deeds.wards() > 0 ? 5 : 0);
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

    private static WarDeeds of(Player player, Instant warStartedAt) {
        final WarDeeds deeds = WarDeeds.KEY.require(player);
        return warStartedAt.equals(deeds.warStartedAt()) ? deeds : WarDeeds.NONE;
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
