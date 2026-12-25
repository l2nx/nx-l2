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
package app.l2nx.highfive.fame;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Points a player earns in person, for the time spent in a siege and in some contests. The client calls them reputation. */
public final class Fame {
    private static final ComponentKey<Points> POINTS = ComponentKey.of(Points.class);
    private static final ComponentKey<Gain> GAIN = ComponentKey.of(Gain.class);
    private static final int LOWEST_LEVEL = 40;
    private static final int LOWEST_CLASS_LEVEL = 2;

    private Fame() {}

    private record Points(int value) {}

    private record Gain(ScheduledFuture<?> timer) {}

    public static int of(Player player) {
        final Points points = POINTS.get(player);
        return points == null ? 0 : points.value();
    }

    /** Never below zero, nor above what the server allows. */
    public static void set(Player player, int value) {
        final int points = Math.clamp(value, 0, GameSettings.FAME.get().most());
        if (points == 0) {
            POINTS.detach(player);
        } else {
            POINTS.attach(player, new Points(points));
        }
    }

    /** Until {@link #stopGaining}; a gain that runs already goes on as it is. */
    public static void gainEach(Player player, Duration interval, int amount) {
        if (!GameSettings.FAME.get().enabled()
                || (player.getLevel() < LOWEST_LEVEL)
                || (player.getPlayerClass().level() < LOWEST_CLASS_LEVEL)
                || (GAIN.get(player) != null)) {
            return;
        }
        final long millis = interval.toMillis();
        GAIN.attach(
                player,
                new Gain(WorldPartition.loop()
                        .scheduleAtFixedRate(() -> gain(player, amount), millis, millis, TimeUnit.MILLISECONDS)));
    }

    public static void stopGaining(Player player) {
        final Gain gain = GAIN.get(player);
        if (gain != null) {
            gain.timer().cancel(false);
            GAIN.detach(player);
        }
    }

    private static void gain(Player player, int amount) {
        if (player.isDead() && !GameSettings.FAME.get().forTheDead()) {
            return;
        }
        if (((player.getClient() == null) || player.getClient().isDetached()) && !OfflineTradeConfig.OFFLINE_FAME) {
            return;
        }
        set(player, of(player) + amount);
        player.tell(MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_REPUTATION)
                .number(amount)
                .build());
        player.updateUserInfo();
    }
}
