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
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vitality.model.Recommendation;
import app.l2nx.highfive.vitality.repository.CharacterRecommendation;
import app.l2nx.highfive.vitality.repository.CharacterRecommendationRepository;
import app.l2nx.highfive.vitality.repository.RecommendationTable;
import app.l2nx.highfive.vitality.view.RecommendationsShown;
import app.l2nx.highfive.vitality.view.RecommendationsShown.BonusTime;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Players recommend each other; what a player has received raises the experience while the bonus time runs. */
@Component
@RequiredArgsConstructor
public class Recommendations implements PlayerLifecycle {
    public static final int MAX_RECEIVED = 255;
    private static final int MAX_LEFT_TO_GIVE = 255;

    private static final int DAILY_SUPPLY = 20;
    private static final int DAILY_LOSS = 20;
    private static final long DAILY_BONUS_MILLIS = 3_600_000;

    private static final long FIRST_SUPPLY_MILLIS = 7_200_000;
    private static final long SUPPLY_PERIOD_MILLIS = 3_600_000;
    private static final int FIRST_SUPPLY = 10;

    /** Percent, by ten levels of the player and by ten received recommendations. */
    // @formatter:off
    private static final int[][] BONUS_PERCENT = {
        {25, 50, 50, 50, 50, 50, 50, 50, 50, 50},
        {16, 33, 50, 50, 50, 50, 50, 50, 50, 50},
        {12, 25, 37, 50, 50, 50, 50, 50, 50, 50},
        {10, 20, 30, 40, 50, 50, 50, 50, 50, 50},
        {8, 16, 25, 33, 41, 50, 50, 50, 50, 50},
        {7, 14, 21, 28, 35, 42, 50, 50, 50, 50},
        {6, 12, 18, 25, 31, 37, 43, 50, 50, 50},
        {5, 11, 16, 22, 27, 33, 38, 44, 50, 50},
        {5, 10, 15, 20, 25, 30, 35, 40, 45, 50},
    };
    // @formatter:on

    private final RecommendationTable table;
    private final CharacterRecommendationRepository stored;

    public static int receivedBy(Player player) {
        return Recommendation.KEY.require(player).getReceived();
    }

    public static int leftToGive(Player player) {
        return Recommendation.KEY.require(player).getLeftToGive();
    }

    public static void setReceived(Player player, int received) {
        Recommendation.KEY.require(player).setReceived(Math.clamp(received, 0, MAX_RECEIVED));
    }

    /** The caller has checked that the player has one to give and the target can take it. */
    public static void recommend(Player player, Player target) {
        setReceived(target, receivedBy(target) + 1);
        Recommendation.KEY.require(player).setLeftToGive(leftToGive(player) - 1);
    }

    /** What the experience and the SP of a player are multiplied by. */
    public static double multiplierOf(Player player) {
        return 1 + (bonusPercent(player) / 100.0);
    }

    /** Lets the bonus time run on; nothing happens while it runs, is paused or has run out. */
    public static void startBonus(Player player) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        if ((recommendation.getCountdown() != null) || recommendation.isPaused()) {
            return;
        }
        if (recommendation.getBonusMillisLeft() > 0) {
            recommendation.setCountdown(WorldPartition.loop()
                    .schedule(() -> show(player), recommendation.getBonusMillisLeft(), TimeUnit.MILLISECONDS));
        }
        show(player);
    }

    /** Holds the bonus time: the bonus counts and does not run out. Without any time left there is no bonus. */
    public static void pauseBonus(Player player) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        stopCountdown(recommendation, recommendation.timeLeftMillis());
        recommendation.setPaused(true);
        show(player);
    }

    public static void endPause(Player player) {
        Recommendation.KEY.require(player).setPaused(false);
        show(player);
    }

    /** Starts the bonus time again from what the daily reset has left. */
    public static void restartBonus(Player player) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        stopCountdown(recommendation, recommendation.getBonusMillisLeft());
        startBonus(player);
    }

    /** The daily reset of a character in memory; the save stores the day, so a second run on it changes nothing. */
    public static void resetDaily(Player player, LocalDate day) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        if (day.equals(recommendation.getResetOn())) {
            return;
        }
        recommendation.setResetOn(day);
        recommendation.setLeftToGive(DAILY_SUPPLY);
        recommendation.setBonusMillisLeft(DAILY_BONUS_MILLIS);
        setReceived(player, recommendation.getReceived() - DAILY_LOSS);
        show(player);
        player.broadcastUserInfo();
    }

    public static void show(Player player) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        final int secondsLeft = secondsLeft(recommendation);
        player.getPort()
                .emit(RecommendationsShown.builder()
                        .leftToGive(recommendation.getLeftToGive())
                        .received(recommendation.getReceived())
                        .bonusSecondsLeft(secondsLeft)
                        .bonusPercent(bonusPercent(player))
                        .bonusTime(
                                !hasBonusTime(recommendation)
                                        ? BonusTime.OVER
                                        : recommendation.isPaused() ? BonusTime.PAUSED : BonusTime.RUNNING)
                        .build());
    }

    /** The daily reset of all stored characters but these. */
    public void resetStored(LocalDate day, Collection<UUID> except) {
        stored.resetDaily(day, DAILY_SUPPLY, DAILY_BONUS_MILLIS, DAILY_LOSS, except);
    }

    public void resetStored(UUID characterId, LocalDate day) {
        stored.resetDaily(characterId, day, DAILY_SUPPLY, DAILY_BONUS_MILLIS, DAILY_LOSS);
    }

    /** A new character has no row and starts with the supply of a day. */
    @Override
    public void loaded(Player player, SavedRows saved) {
        final Recommendation recommendation = new Recommendation();
        final List<CharacterRecommendation> rows = saved.of(table);
        if (rows.isEmpty()) {
            recommendation.setLeftToGive(DAILY_SUPPLY);
            recommendation.setBonusMillisLeft(DAILY_BONUS_MILLIS);
        } else {
            final CharacterRecommendation row = rows.getFirst();
            recommendation.setReceived(row.received());
            recommendation.setLeftToGive(row.leftToGive());
            recommendation.setBonusMillisLeft(row.bonusTimeLeftMs());
            recommendation.setResetOn(row.dailyResetOn());
        }
        Recommendation.KEY.attach(player, recommendation);
    }

    /** Not for the offline traders and players restored at the start of the server: they are supplied with nothing. */
    @Override
    public void entered(Player player) {
        if (!GameSettings.NEVIT.get().enabled() || player.isInOfflineMode()) {
            return;
        }
        startBonus(player);
        Recommendation.KEY
                .require(player)
                .setSupply(WorldPartition.loop()
                        .scheduleAtFixedRate(
                                () -> supply(player),
                                FIRST_SUPPLY_MILLIS,
                                SUPPLY_PERIOD_MILLIS,
                                TimeUnit.MILLISECONDS));
    }

    @Override
    public void leaving(Player player) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        stopCountdown(recommendation, recommendation.timeLeftMillis());
        final ScheduledFuture<?> supply = recommendation.getSupply();
        if (supply != null) {
            supply.cancel(false);
        }
    }

    private static void stopCountdown(Recommendation recommendation, long millisLeft) {
        if (recommendation.getCountdown() != null) {
            recommendation.getCountdown().cancel(false);
            recommendation.setCountdown(null);
        }
        recommendation.setBonusMillisLeft(millisLeft);
    }

    // Ten after two hours in the game, then one every hour.
    private static void supply(Player player) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        final int given = recommendation.isFirstSupplyGiven() ? 1 : FIRST_SUPPLY;
        recommendation.setFirstSupplyGiven(true);
        recommendation.setLeftToGive(Math.min(MAX_LEFT_TO_GIVE, recommendation.getLeftToGive() + given));
        player.getPort().emit(MessageShown.of(MessageKey.RECOMMENDATIONS_OBTAINED, new MessageParam.Numeric(given)));
        player.updateUserInfo();
    }

    private static int bonusPercent(Player player) {
        final Recommendation recommendation = Recommendation.KEY.require(player);
        final int received = recommendation.getReceived();
        if (!player.isOnline() || (received == 0) || !hasBonusTime(recommendation)) {
            return 0;
        }
        return BONUS_PERCENT[player.getLevel() / 10][(Math.min(100, received) - 1) / 10];
    }

    // A pause holds the time that is left: it gives none to a bonus that has run out.
    private static boolean hasBonusTime(Recommendation recommendation) {
        return recommendation.isPaused() ? recommendation.getBonusMillisLeft() > 0 : secondsLeft(recommendation) > 0;
    }

    private static int secondsLeft(Recommendation recommendation) {
        final ScheduledFuture<?> countdown = recommendation.getCountdown();
        return countdown == null ? 0 : (int) Math.max(0, countdown.getDelay(TimeUnit.SECONDS));
    }
}
