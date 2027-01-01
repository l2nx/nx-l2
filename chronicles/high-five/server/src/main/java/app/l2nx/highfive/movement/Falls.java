/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** A player that comes down too far at once is hurt when it lands. */
public final class Falls {
    private static final ComponentKey<Fall> FALL = ComponentKey.of(Fall.class);
    private static final int WAY_DOWN_MILLIS = 1_000;
    private static final int LANDING_MILLIS = 1_500;

    private Falls() {}

    private static final class Fall {
        private long downUntil;
        /** By the first step of the way down, 0 before it. */
        private int damage;

        private ScheduledFuture<?> landing;
    }

    /**
     * The player comes to this height.
     *
     * @return whether it is on its way down already, and nothing is made of its height
     */
    public static boolean isFalling(Player player, int z) {
        if (player.isDead() || player.isFlying() || player.isFlyingMounted() || player.isInsideZone(ZoneId.WATER)) {
            return false;
        }
        final Fall before = FALL.get(player);
        if ((before != null) && (ClockBridge.gameMillis() < before.downUntil)) {
            return true;
        }

        final int height = player.getZ() - z;
        // Without geodata a height the client corrects would pass for a fall.
        if ((height > player.getBaseTemplate().getSafeFallHeight()) && Geo.covers(player.getX(), player.getY())) {
            fall(player, height);
        }
        return false;
    }

    private static void fall(Player player, int height) {
        ignore(player);
        final Fall fall = FALL.require(player);
        if (fall.damage == 0) {
            fall.damage = (int) Formulas.calcFallDam(player, height);
        }
        if (fall.landing != null) {
            fall.landing.cancel(false);
        }
        fall.landing = WorldPartition.loop().schedule(() -> land(player, fall), LANDING_MILLIS, TimeUnit.MILLISECONDS);
    }

    private static void land(Player player, Fall fall) {
        if ((fall.damage > 0) && !player.isInvul()) {
            final double before = player.getCurrentHp();
            player.reduceCurrentHp(Math.min(fall.damage, before - 1), null, false, true, null);
            final int lost = (int) Math.round(before - player.getCurrentHp());
            if (lost > 0) {
                player.tell(MessageShown.builder(MessageKey.YOU_RECEIVED_S1_FALLING_DAMAGE)
                        .number(lost)
                        .build());
            }
        }
        fall.damage = 0;
    }

    /** For a moment no height is a fall. */
    public static void ignore(Player player) {
        Fall fall = FALL.get(player);
        if (fall == null) {
            fall = new Fall();
            FALL.attach(player, fall);
        }
        fall.downUntil = ClockBridge.gameMillis() + WAY_DOWN_MILLIS;
    }
}
