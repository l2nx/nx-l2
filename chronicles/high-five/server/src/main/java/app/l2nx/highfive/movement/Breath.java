/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** A player in the water holds its breath, and loses HP once it is out of it. */
public final class Breath {
    private static final ComponentKey<Held> HELD = ComponentKey.of(Held.class);
    /** With the breath of a hundred percent. */
    private static final int MILLIS = 60_000;

    private static final int LOSS_INTERVAL_MILLIS = 1_000;

    private Breath() {}

    private record Held(ScheduledFuture<?> loss) {}

    /** Begins or ends with the zone the player is in now. */
    public static void follow(Player player) {
        if (player.isInsideZone(ZoneId.WATER)) {
            hold(player);
        } else {
            release(player);
        }
    }

    public static boolean isHeld(Player player) {
        return HELD.get(player) != null;
    }

    private static void hold(Player player) {
        if (player.isDead() || isHeld(player)) {
            return;
        }
        final double percent =
                player.calcStat(Stat.BREATH, player.getBaseTemplate().getBaseBreath());
        final int millis = (int) (MILLIS * (percent / 100));
        player.tell(GaugeShown.full(player, Gauge.BREATH, millis));
        HELD.attach(
                player,
                new Held(WorldPartition.loop()
                        .scheduleAtFixedRate(
                                () -> loseHp(player), millis, LOSS_INTERVAL_MILLIS, TimeUnit.MILLISECONDS)));
    }

    public static void release(Player player) {
        final Held held = HELD.get(player);
        if (held == null) {
            return;
        }
        held.loss.cancel(false);
        HELD.detach(player);
        player.tell(GaugeShown.gone(player, Gauge.BREATH));
    }

    private static void loseHp(Player player) {
        // Between two places it is in no water; whether it is again is asked when it arrives.
        if (player.isTeleporting()) {
            return;
        }
        final double before = player.getCurrentHp();
        player.reduceCurrentHp(Math.max(1, player.getMaxHp() / 100.0), player, false, false, null);
        final int lost = (int) Math.round(before - player.getCurrentHp());
        if (lost > 0) {
            player.tell(MessageShown.builder(MessageKey.YOU_HAVE_TAKEN_S1_DAMAGE_BECAUSE_YOU_WERE_UNABLE_TO_BREATHE)
                    .number(lost)
                    .build());
        }
    }
}
