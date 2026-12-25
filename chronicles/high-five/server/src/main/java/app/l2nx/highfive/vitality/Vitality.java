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
package app.l2nx.highfive.vitality;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vitality.view.VitalityShown;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Component;

/** The vitality of a player: kills use it up, a peace zone and the time away give it back. */
@Component
public class Vitality implements PlayerLifecycle {
    private static final ComponentKey<VitalityReserve> VITALITY_RESERVE = ComponentKey.of(VitalityReserve.class);

    public static final int MIN_POINTS = 1;
    public static final int MAX_POINTS = 20_000;
    public static final int MAX_LEVEL = 4;
    /** The most points of the levels 0 to 3. */
    private static final int[] LEVEL_LIMITS = {240, 2_000, 13_000, 17_000};

    private static final long RECOVERY_PERIOD_MILLIS = 60_000;

    /** What was stored for a character. */
    public static void startWith(Player player, int points) {
        VITALITY_RESERVE.attach(player, new VitalityReserve(Math.clamp(points, MIN_POINTS, MAX_POINTS)));
    }

    public static int pointsOf(Player player) {
        return (int) VITALITY_RESERVE.require(player).getPoints();
    }

    public static int levelOf(Player player) {
        return Nevit.isBlessed(player)
                ? MAX_LEVEL
                : level(VITALITY_RESERVE.require(player).getPoints());
    }

    /** @param level 0 to 3 */
    public static int limitOf(int level) {
        return LEVEL_LIMITS[level];
    }

    /** What the experience for a kill is multiplied by. */
    public static double multiplierOf(Player player) {
        if (!GameSettings.VITALITY.get().enabled()) {
            return 1;
        }
        final RatesSettings.Vitality vitality = GameSettings.RATES.get().vitality();
        return switch (levelOf(player)) {
            case 1 -> vitality.level1();
            case 2 -> vitality.level2();
            case 3 -> vitality.level3();
            case 4 -> vitality.level4();
            default -> 1;
        };
    }

    public static void set(Player player, int points) {
        final VitalityReserve reserve = VITALITY_RESERVE.require(player);
        final int allowed = Math.clamp(points, MIN_POINTS, MAX_POINTS);
        if (allowed != reserve.getPoints()) {
            reserve.setPoints(allowed);
            show(player);
        }
    }

    /** Adds the points as they are, or takes them when negative. */
    public static void add(Player player, float points) {
        final int before = level(VITALITY_RESERVE.require(player).getPoints());
        change(player, points);
        tellLevel(player, before);
    }

    /** Gives back what the time away from the game is worth; the player is told nothing. */
    public static void recoverAway(Player player, float points) {
        change(player, points);
    }

    /**
     * What a kill does to the vitality, after the rates of the server and what the player wears and is blessed with.
     * @param points negative for what the kill uses up, positive for a raid boss, which gives vitality
     */
    public static void applyKill(Player player, float points) {
        if (!GameSettings.VITALITY.get().enabled() || player.isLucky()) {
            return;
        }
        float change = points;
        if (change < 0) {
            // The blessing turns what is used up into a gain.
            final int rate =
                    Nevit.isBlessed(player) ? -1 : (int) player.calcStat(Stat.VITALITY_CONSUME_RATE, 1, player, null);
            if (rate == 0) {
                return;
            }
            if (rate < 0) {
                change = -change;
            }
        }
        final RatesSettings.Vitality vitality = GameSettings.RATES.get().vitality();
        add(player, change * (change > 0 ? vitality.gained() : vitality.lost()));
    }

    /** A new character has no stored points. */
    @Override
    public void loaded(Player player, SavedRows saved) {
        if (VITALITY_RESERVE.get(player) == null) {
            final VitalitySettings settings = GameSettings.VITALITY.get();
            startWith(player, settings.enabled() ? settings.firstPoints() : MIN_POINTS);
        }
    }

    @Override
    public void entered(Player player) {
        if (GameSettings.VITALITY.get().enabled()) {
            VITALITY_RESERVE
                    .require(player)
                    .setRecovery(WorldPartition.loop()
                            .scheduleAtFixedRate(
                                    () -> recover(player),
                                    RECOVERY_PERIOD_MILLIS,
                                    RECOVERY_PERIOD_MILLIS,
                                    TimeUnit.MILLISECONDS));
        }
    }

    @Override
    public void leaving(Player player) {
        final ScheduledFuture<?> recovery = VITALITY_RESERVE.require(player).getRecovery();
        if (recovery != null) {
            recovery.cancel(false);
        }
    }

    private static void recover(Player player) {
        if (player.isInsideZone(ZoneId.PEACE) && (pointsOf(player) < MAX_POINTS)) {
            add(player, GameSettings.RATES.get().vitality().peaceZone());
            show(player);
        }
    }

    private static void change(Player player, float points) {
        if (GameSettings.VITALITY.get().enabled()) {
            final VitalityReserve reserve = VITALITY_RESERVE.require(player);
            reserve.setPoints(Math.clamp(reserve.getPoints() + points, MIN_POINTS, MAX_POINTS));
        }
    }

    private static int level(float points) {
        int level = 0;
        while ((level < MAX_LEVEL) && (points > LEVEL_LIMITS[level])) {
            level++;
        }
        return level;
    }

    private static void tellLevel(Player player, int before) {
        final int level = level(VITALITY_RESERVE.require(player).getPoints());
        if (level == before) {
            return;
        }
        tell(player, level < before ? MessageKey.VITALITY_DECREASED : MessageKey.VITALITY_INCREASED);
        if (level == 0) {
            tell(player, MessageKey.VITALITY_EXHAUSTED);
        } else if (level == MAX_LEVEL) {
            tell(player, MessageKey.VITALITY_AT_MAXIMUM);
        }
    }

    private static void tell(Player player, MessageKey message) {
        player.getPort().emit(MessageShown.of(message));
    }

    private static void show(Player player) {
        player.getPort().emit(new VitalityShown(pointsOf(player)));
    }

    /** The vitality of a player: it raises the experience for kills, which use it up. */
    @Getter
    @Setter
    private static final class VitalityReserve {
        private float points;
        /** The recovery in a peace zone; {@code null} until the player enters the world, and while vitality is off. */
        private ScheduledFuture<?> recovery;

        public VitalityReserve(float points) {
            this.points = points;
        }
    }
}
