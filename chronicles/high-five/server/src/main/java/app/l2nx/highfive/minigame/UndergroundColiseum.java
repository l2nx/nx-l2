/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.world.combat.CreatureDied;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** The part of a player in a match of the Underground Coliseum. */
@Component
public class UndergroundColiseum implements PlayerLifecycle {
    private static final ComponentKey<ColiseumFighter> COLISEUM_FIGHTER = ComponentKey.of(ColiseumFighter.class);
    private static final ComponentKey<ColiseumScore> COLISEUM_SCORE = ComponentKey.of(ColiseumScore.class);

    public static void enterPoint(Player player, UCTeam team) {
        COLISEUM_FIGHTER.attach(player, new ColiseumFighter(team, true));
        EventPlayers.register(player);
    }

    public static void enterArena(Player player) {
        COLISEUM_FIGHTER.attach(
                player, new ColiseumFighter(COLISEUM_FIGHTER.require(player).team(), false));
        EventPlayers.register(player);
    }

    public static void leave(Player player) {
        COLISEUM_FIGHTER.detach(player);
        COLISEUM_SCORE.detach(player);
        EventPlayers.unregister(player);
    }

    public static boolean isFighting(Player player) {
        return COLISEUM_FIGHTER.get(player) != null;
    }

    public static boolean isAtPoint(Player player) {
        final ColiseumFighter fighter = COLISEUM_FIGHTER.get(player);
        return (fighter != null) && fighter.atPoint();
    }

    public static void countKill(Player player) {
        final ColiseumScore score = scoreOf(player);
        COLISEUM_SCORE.attach(player, new ColiseumScore(score.kills() + 1, score.deaths()));
    }

    public static void countDeath(Player player) {
        final ColiseumScore score = scoreOf(player);
        COLISEUM_SCORE.attach(player, new ColiseumScore(score.kills(), score.deaths() + 1));
    }

    public static int killsOf(Player player) {
        return scoreOf(player).kills();
    }

    public static int deathsOf(Player player) {
        return scoreOf(player).deaths();
    }

    private static ColiseumScore scoreOf(Player player) {
        final ColiseumScore score = COLISEUM_SCORE.get(player);
        return score == null ? ColiseumScore.NONE : score;
    }

    /** The party is left later, and for the team the player is gone from now on. */
    @Override
    public void leaving(Player player) {
        final ColiseumFighter fighter = COLISEUM_FIGHTER.get(player);
        if (fighter != null) {
            fighter.team().onLeave(player);
        }
    }

    @EventListener
    void on(CreatureDied death) {
        if (!(death.creature() instanceof Player player) || (death.killer() == null)) {
            return;
        }
        final Player killer = death.killer().controller();
        final ColiseumFighter fighter = COLISEUM_FIGHTER.get(player);
        if ((killer != null) && (fighter != null)) {
            fighter.team().onKill(player, killer);
        }
    }

    /**
     * A player in a match of the Underground Coliseum, from its start to its end.
     * @param atPoint still in the closed room of the start, not in the arena
     */
    private record ColiseumFighter(UCTeam team, boolean atPoint) {}

    /**
     * What a player adds to the record of a match of the Underground Coliseum. It is apart from {@link ColiseumFighter}:
     * a team counts from its registration, before the match starts.
     */
    private record ColiseumScore(int kills, int deaths) {
        public static final ColiseumScore NONE = new ColiseumScore(0, 0);
    }
}
