/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.managers;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPCCafePointInfo;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class PcCafePointsManager implements PlayerLifecycle {
    private static final ComponentKey<PcCafeTime> PC_CAFE_TIME = ComponentKey.of(PcCafeTime.class);

    /** Whoever gets a premium status later gets the points from the next period on. */
    @Override
    public void entered(Player player) {
        if (!PremiumSystemConfig.PC_CAFE_ENABLED
                || !PremiumSystemConfig.PC_CAFE_RETAIL_LIKE
                || player.isInOfflineMode()) {
            return;
        }

        PC_CAFE_TIME.attach(
                player,
                new PcCafeTime(WorldPartition.loop()
                        .scheduleAtFixedRate(
                                () -> giveForTime(player),
                                PremiumSystemConfig.PC_CAFE_REWARD_TIME,
                                PremiumSystemConfig.PC_CAFE_REWARD_TIME,
                                TimeUnit.MILLISECONDS)));
    }

    @Override
    public void leaving(Player player) {
        final PcCafeTime time = PC_CAFE_TIME.get(player);
        if (time != null) {
            time.task().cancel(false);
            PC_CAFE_TIME.detach(player);
        }
    }

    private static void giveForTime(Player player) {
        if ((!player.hasPremiumStatus() && PremiumSystemConfig.PC_CAFE_ONLY_PREMIUM) || player.isInOfflineMode()) {
            return;
        }

        int points = PremiumSystemConfig.ACQUISITION_PC_CAFE_RETAIL_LIKE_POINTS;

        if (player.getPcCafePoints() >= PremiumSystemConfig.PC_CAFE_MAX_POINTS) {
            player.tell(
                    MessageKey
                            .THE_MAXIMUM_ACCUMULATION_ALLOWED_OF_PC_CAFE_POINTS_HAS_BEEN_EXCEEDED_YOU_CAN_NO_LONGER_ACQUIRE_PC_CAFE_POINTS);
            return;
        }

        if (PremiumSystemConfig.PC_CAFE_RANDOM_POINT) {
            final int minPoints = points / 2;
            points = minPoints < points ? ClockBridge.random().nextInt(minPoints, points + 1) : minPoints;
        }

        MessageShownBuilder message = null;
        if (PremiumSystemConfig.PC_CAFE_ENABLE_DOUBLE_POINTS
                && (ClockBridge.random().nextInt(100) < PremiumSystemConfig.PC_CAFE_DOUBLE_POINTS_CHANCE)) {
            points *= 2;
            message = MessageShown.builder(MessageKey.DOUBLE_POINTS_YOU_ACQUIRED_S1_PC_BANG_POINT);
        } else {
            message = MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_PC_CAFE_POINTS);
        }

        if ((player.getPcCafePoints() + points) > PremiumSystemConfig.PC_CAFE_MAX_POINTS) {
            points = PremiumSystemConfig.PC_CAFE_MAX_POINTS - player.getPcCafePoints();
        }

        message.number(points);
        player.tell(message.build());
        player.setPcCafePoints(player.getPcCafePoints() + points);
        player.sendPacket(new ExPCCafePointInfo(player.getPcCafePoints(), points, 1));
    }

    public static void givePcCafePoint(Player player, double exp) {
        if (PremiumSystemConfig.PC_CAFE_RETAIL_LIKE
                || !PremiumSystemConfig.PC_CAFE_ENABLED
                || player.isInsideZone(ZoneId.PEACE)
                || player.isInsideZone(ZoneId.PVP)
                || player.isInsideZone(ZoneId.SIEGE)
                || (player.isOnlineInt() == 0)
                || player.isJailed()) {
            return;
        }

        // PC-points only premium accounts.
        if (PremiumSystemConfig.PC_CAFE_ONLY_PREMIUM && !player.hasPremiumStatus()) {
            return;
        }

        if (player.getPcCafePoints() >= PremiumSystemConfig.PC_CAFE_MAX_POINTS) {
            final MessageShownBuilder message = MessageShown.builder(
                    MessageKey
                            .THE_MAXIMUM_ACCUMULATION_ALLOWED_OF_PC_CAFE_POINTS_HAS_BEEN_EXCEEDED_YOU_CAN_NO_LONGER_ACQUIRE_PC_CAFE_POINTS);
            player.tell(message.build());
            return;
        }

        int points = (int) (exp * 0.0001 * PremiumSystemConfig.PC_CAFE_POINT_RATE);
        if (PremiumSystemConfig.PC_CAFE_RANDOM_POINT) {
            final int minPoints = points / 2;
            points = minPoints < points ? ClockBridge.random().nextInt(minPoints, points + 1) : minPoints;
        }

        if ((points == 0)
                && (exp > 0)
                && PremiumSystemConfig.PC_CAFE_REWARD_LOW_EXP_KILLS
                && (ClockBridge.random().nextInt(100) < PremiumSystemConfig.PC_CAFE_LOW_EXP_KILLS_CHANCE)) {
            points = 1; // minimum points
        }

        if (points <= 0) {
            return;
        }

        MessageShownBuilder message = null;
        if (PremiumSystemConfig.PC_CAFE_ENABLE_DOUBLE_POINTS
                && (ClockBridge.random().nextInt(100) < PremiumSystemConfig.PC_CAFE_DOUBLE_POINTS_CHANCE)) {
            points *= 2;
            message = MessageShown.builder(MessageKey.DOUBLE_POINTS_YOU_ACQUIRED_S1_PC_BANG_POINT);
        } else {
            message = MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_PC_CAFE_POINTS);
        }

        if ((player.getPcCafePoints() + points) > PremiumSystemConfig.PC_CAFE_MAX_POINTS) {
            points = PremiumSystemConfig.PC_CAFE_MAX_POINTS - player.getPcCafePoints();
        }

        message.number(points);
        player.tell(message.build());
        player.setPcCafePoints(player.getPcCafePoints() + points);
        player.sendPacket(new ExPCCafePointInfo(player.getPcCafePoints(), points, 0));
    }

    /** Up to the maximum; the client shows the change. */
    public static void change(Player player, long change) {
        player.setPcCafePoints(
                (int) Math.min(PremiumSystemConfig.PC_CAFE_MAX_POINTS, player.getPcCafePoints() + change));
        player.sendPacket(new ExPCCafePointInfo(player.getPcCafePoints(), (int) change, 0));
    }

    private record PcCafeTime(ScheduledFuture<?> task) {}
}
