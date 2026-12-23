/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.ExperienceLossData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.stats.Stat;

/** The experience the last death has cost, and what comes back of it. */
public final class LostExp {
    private static final ComponentKey<Before> BEFORE = ComponentKey.of(Before.class);

    private LostExp() {}

    /** @param exp what the player had before the death */
    private record Before(long exp) {}

    /** @param before as it is stored, 0 when the last death has cost nothing or it was given back */
    public static void load(Player player, long before) {
        if (before > 0) {
            BEFORE.attach(player, new Before(before));
        }
    }

    /** @return what the player had before the death, 0 when nothing is to be given back */
    public static long before(Player player) {
        final Before before = BEFORE.get(player);
        return before == null ? 0 : before.exp();
    }

    public static long of(Player player) {
        final Before before = BEFORE.get(player);
        return before == null ? 0 : Math.max(0, before.exp() - player.getExp());
    }

    public static void forget(Player player) {
        BEFORE.detach(player);
    }

    /** Once for each death, however little it was. */
    public static void giveBack(Player player, double percent) {
        if (BEFORE.get(player) != null) {
            player.getStat().addExp(Math.round((of(player) * percent) / 100));
            forget(player);
        }
    }

    /** @param killer {@code null} for a price that is paid like a death */
    public static void take(Player player, Creature killer, boolean atWar) {
        final long lost = costOfADeath(player, killer, atWar);
        load(player, player.getExp());
        player.getStat().removeExp(lost);
    }

    private static long costOfADeath(Player player, Creature killer, boolean atWar) {
        if (player.isOnEvent()) {
            return 0;
        }
        final long ofTheLevel = expOfTheLevel(player);
        // Never more than a tenth of the level.
        final long lost = Math.min(Math.round((ofTheLevel * percentLost(player, killer)) / 100), ofTheLevel / 10);
        return player.isFestivalParticipant() || atWar ? lost / 4 : lost;
    }

    private static double percentLost(Player player, Creature killer) {
        double percent = ExperienceLossData.getInstance().getPercentLost(player.getLevel());
        if (killer != null) {
            if (killer.isRaid()) {
                percent *= player.calcStat(Stat.REDUCE_EXP_LOST_BY_RAID, 1);
            } else if (killer.isMonster()) {
                percent *= player.calcStat(Stat.REDUCE_EXP_LOST_BY_MOB, 1);
            } else if (killer.isPlayable()) {
                percent *= player.calcStat(Stat.REDUCE_EXP_LOST_BY_PVP, 1);
            }
        }
        return player.getKarma() > 0 ? percent * RatesConfig.RATE_KARMA_EXP_LOST : percent;
    }

    /** At the highest level, which has no next one, of the level before. */
    private static long expOfTheLevel(Player player) {
        final int level =
                Math.min(player.getLevel(), ExperienceData.getInstance().getMaxLevel() - 1);
        return player.getStat().getExpForLevel(level + 1) - player.getStat().getExpForLevel(level);
    }
}
