/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.combat.DeathPenaltySettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;

/** The death that costs all a death can cost: experience, one thing out of the bag, karma and a level of the penalty. */
public final class KarmaDeath {
    /** So little that the death takes all of it. */
    public static final int KARMA = 150;

    private KarmaDeath() {}

    public static void prepare(Player player) {
        Karma.set(player, KARMA);
        Kills.setMurders(player, GameSettings.PVP.get().drop().minMurders());
        player.getStat().setExp(expBefore(player));
    }

    /** All of its level, so the death takes none of it away. */
    public static long expBefore(Player player) {
        return player.getStat().getExpForLevel(player.getLevel() + 1) - 1;
    }

    /** Runs the work while nothing of the loss is left to chance. */
    public static void sure(Runnable work) {
        try (ChangedSetting<RatesSettings> _ = ChangedSetting.of(
                        GameSettings.RATES,
                        "murderer-loss.chance=100",
                        "murderer-loss.carried=100",
                        "murderer-loss.most=1");
                ChangedSetting<DeathPenaltySettings> _ = ChangedSetting.of(GameSettings.DEATH_PENALTY, "chance=100")) {
            work.run();
        }
    }
}
