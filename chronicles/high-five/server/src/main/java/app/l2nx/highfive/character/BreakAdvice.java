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
package app.l2nx.highfive.character;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Every two hours of play a player is advised to take a break. */
public final class BreakAdvice {
    private static final ComponentKey<Ticking> TICKING = ComponentKey.of(Ticking.class);
    private static final int HOURS = 2;

    private BreakAdvice() {}

    private record Ticking(ScheduledFuture<?> timer) {}

    public static void begin(Player player) {
        if (TICKING.get(player) == null) {
            TICKING.attach(
                    player,
                    new Ticking(WorldPartition.loop()
                            .scheduleAtFixedRate(() -> advise(player), HOURS, HOURS, TimeUnit.HOURS)));
        }
    }

    private static void advise(Player player) {
        if (player.isOnline()) {
            player.tell(MessageKey.YOU_HAVE_BEEN_PLAYING_FOR_AN_EXTENDED_PERIOD_OF_TIME_PLEASE_CONSIDER_TAKING_A_BREAK);
        } else {
            end(player);
        }
    }

    public static void end(Player player) {
        final Ticking ticking = TICKING.get(player);
        if (ticking != null) {
            ticking.timer().cancel(false);
            TICKING.detach(player);
        }
    }
}
