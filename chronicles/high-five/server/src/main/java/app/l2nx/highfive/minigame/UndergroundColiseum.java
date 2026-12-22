/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.minigame.model.ColiseumFighter;
import app.l2nx.highfive.minigame.model.ColiseumScore;
import app.l2nx.highfive.world.combat.CreatureDied;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** The part of a player in a match of the Underground Coliseum. */
@Component
public class UndergroundColiseum {
    public static void enterPoint(Player player) {
        ColiseumFighter.KEY.attach(player, new ColiseumFighter(true));
        player.setRegisteredOnEvent(true);
    }

    public static void enterArena(Player player) {
        ColiseumFighter.KEY.attach(player, new ColiseumFighter(false));
        player.setRegisteredOnEvent(true);
    }

    public static void leave(Player player) {
        ColiseumFighter.KEY.detach(player);
        ColiseumScore.KEY.detach(player);
        player.setRegisteredOnEvent(false);
    }

    public static boolean isFighting(Player player) {
        return ColiseumFighter.KEY.get(player) != null;
    }

    public static boolean isAtPoint(Player player) {
        final ColiseumFighter fighter = ColiseumFighter.KEY.get(player);
        return (fighter != null) && fighter.atPoint();
    }

    public static void countKill(Player player) {
        final ColiseumScore score = scoreOf(player);
        ColiseumScore.KEY.attach(player, new ColiseumScore(score.kills() + 1, score.deaths()));
    }

    public static void countDeath(Player player) {
        final ColiseumScore score = scoreOf(player);
        ColiseumScore.KEY.attach(player, new ColiseumScore(score.kills(), score.deaths() + 1));
    }

    public static int killsOf(Player player) {
        return scoreOf(player).kills();
    }

    public static int deathsOf(Player player) {
        return scoreOf(player).deaths();
    }

    private static ColiseumScore scoreOf(Player player) {
        final ColiseumScore score = ColiseumScore.KEY.get(player);
        return score == null ? ColiseumScore.NONE : score;
    }

    @EventListener
    void on(CreatureDied death) {
        if (!(death.creature() instanceof Player player) || (death.killer() == null)) {
            return;
        }
        final Player killer = death.killer().controller();
        final Party party = player.getParty();
        if ((killer != null) && (party != null) && (party.getUCState() instanceof UCTeam team)) {
            team.onKill(player, killer);
        }
    }
}
