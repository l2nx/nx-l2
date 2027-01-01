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
package app.l2nx.highfive.vitality;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vitality.model.NevitProgress;
import app.l2nx.highfive.vitality.repository.NevitProgressTable;
import app.l2nx.highfive.vitality.view.NevitBlessingShown;
import app.l2nx.highfive.vitality.view.NevitHuntShown;
import app.l2nx.highfive.vitality.view.NevitPointsShown;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Hunting earns a player points, enough of them bring the blessing of Nevit for a time. Points, the hunting time of the
 * day and what is left of the blessing are variables of the player, so they are saved with it.
 *
 * @author Janiko
 */
@Component
@RequiredArgsConstructor
public class Nevit implements PlayerLifecycle {
    static final ComponentKey<NevitBlessing> NEVIT_BLESSING = ComponentKey.of(NevitBlessing.class);
    private static final ComponentKey<NevitHunt> NEVIT_HUNT = ComponentKey.of(NevitHunt.class);

    private static final int TICK_SECONDS = 30;
    private static final int TICK_POINTS = 72;

    private final NevitProgressTable table;

    public static boolean isBlessed(Player player) {
        return NEVIT_BLESSING.get(player) != null;
    }

    /** The hourglass of Nevit is on the player: its recommendations do not run out. */
    public static boolean hasHourglass(Player player) {
        return player.getEffectList().getFirstEffect(EffectType.NEVITS_HOURGLASS) != null;
    }

    public static void addPoints(Player player, int value) {
        // There are some beside a blessing when its rest went on after they were earned.
        final int points = pointsOf(player) + (isBlessed(player) ? 0 : value);
        final NevitSettings settings = GameSettings.NEVIT.get();
        final boolean earned = (points > settings.pointsNeeded()) && !isBlessed(player) && mayBeBlessed(player);
        change(player, progress -> progress.points(earned ? 0 : Math.min(points, settings.pointsNeeded())));
        if (earned) {
            bless(player, (int) settings.blessingLasts().toSeconds());
        }
        switch (percentOf(player)) {
            case 45 -> tell(player, MessageKey.NEVIT_BLESSING_STARTS_TO_SHOW);
            case 50 -> tell(player, MessageKey.NEVIT_BLESSING_GROWS);
            case 75 -> tell(player, MessageKey.NEVIT_BLESSING_IS_NEAR);
            default -> {}
        }
        show(player, new NevitPointsShown(pointsOf(player)));
    }

    /** The player gains experience outside a peace zone: the hunting time of the day runs until the next tick. */
    public static void hunt(Player player) {
        if ((NEVIT_HUNT.get(player) == null) && hasHuntingTime(player)) {
            NEVIT_HUNT.attach(
                    player,
                    new NevitHunt(WorldPartition.loop().schedule(() -> tick(player), TICK_SECONDS, TimeUnit.SECONDS)));
            showHunt(player, false);
        }
    }

    public static void stopHunt(Player player) {
        cancelTick(player);
        showHunt(player, true);
    }

    public static void resetHuntingTime(Player player) {
        setHuntingSeconds(player, 0);
        // After a crash the next entry asks whether the player was away at the reset.
        PlayTimes.seen(player);
        showHunt(player, NEVIT_HUNT.get(player) == null);
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        NevitProgress.KEY.attach(
                player,
                saved.of(table).stream()
                        .map(row -> new NevitProgress(row.points(), row.huntingSeconds(), row.blessingSeconds()))
                        .findFirst()
                        .orElse(NevitProgress.NONE));
    }

    /** Not for the offline traders and players restored at the start of the server. */
    @Override
    public void entered(Player player) {
        if (!GameSettings.NEVIT.get().enabled() || player.isInOfflineMode()) {
            return;
        }
        if (wasAwayAtTheReset(player)) {
            setHuntingSeconds(player, 0);
        }
        show(player, new NevitPointsShown(pointsOf(player)));
        showHunt(player, true);
        bless(player, NevitProgress.KEY.require(player).blessingSeconds());
        final int percent = percentOf(player);
        if (percent >= 75) {
            tell(player, MessageKey.NEVIT_BLESSING_IS_NEAR);
        } else if (percent >= 50) {
            tell(player, MessageKey.NEVIT_BLESSING_GROWS);
        } else if (percent >= 45) {
            tell(player, MessageKey.NEVIT_BLESSING_STARTS_TO_SHOW);
        }
    }

    @Override
    public void leaving(Player player) {
        cancelTick(player);
        final NevitBlessing blessing = NEVIT_BLESSING.get(player);
        if (blessing != null) {
            setBlessingSeconds(player, (int) Math.max(0, blessing.end().getDelay(TimeUnit.SECONDS)));
            blessing.end().cancel(false);
            NEVIT_BLESSING.detach(player);
        }
    }

    private static void tick(Player player) {
        NEVIT_HUNT.detach(player);
        final int seconds = Math.min(
                (int) GameSettings.NEVIT.get().huntingTime().toSeconds(), huntingSecondsOf(player) + TICK_SECONDS);
        setHuntingSeconds(player, seconds);
        if (!hasHuntingTime(player)) {
            showHunt(player, true);
            return;
        }
        addPoints(player, TICK_POINTS);
        if ((seconds % 60) == 0) {
            showHunt(player, false);
        }
    }

    private static void bless(Player player, int seconds) {
        if ((seconds <= 0) || !mayBeBlessed(player)) {
            return;
        }
        setBlessingSeconds(player, seconds);
        NEVIT_BLESSING.attach(
                player,
                new NevitBlessing(
                        WorldPartition.loop().schedule(() -> endBlessing(player), seconds, TimeUnit.SECONDS)));
        show(player, new NevitBlessingShown(seconds));
        tell(player, MessageKey.NEVIT_BLESSED);
        VisualEffects.start(player, true, AbnormalVisualEffect.NAVIT_ADVENT);
    }

    private static void endBlessing(Player player) {
        NEVIT_BLESSING.detach(player);
        setBlessingSeconds(player, 0);
        if (GameSettings.NEVIT.get().blessedAnyTime()) {
            setHuntingSeconds(player, 0);
        }
        show(player, new NevitBlessingShown(0));
        show(player, new NevitPointsShown(pointsOf(player)));
        tell(player, MessageKey.NEVIT_BLESSING_ENDED);
        VisualEffects.stop(player, true, AbnormalVisualEffect.NAVIT_ADVENT);
    }

    private static void cancelTick(Player player) {
        final NevitHunt hunt = NEVIT_HUNT.get(player);
        if (hunt != null) {
            hunt.tick().cancel(false);
            NEVIT_HUNT.detach(player);
        }
    }

    // The hunting time of all players starts again at 06:30, with the other daily tasks.
    private static boolean wasAwayAtTheReset(Player player) {
        final ZonedDateTime now = ZonedDateTime.now(ClockBridge.wallClock());
        final ZonedDateTime today = now.with(LocalTime.of(6, 30));
        final ZonedDateTime last = now.isBefore(today) ? today.minusDays(1) : today;
        return PlayTimes.previousAccessOf(player) < last.toInstant().toEpochMilli();
    }

    private static boolean mayBeBlessed(Player player) {
        return GameSettings.NEVIT.get().blessedAnyTime() || hasHuntingTime(player);
    }

    private static boolean hasHuntingTime(Player player) {
        return huntingSecondsOf(player)
                < (int) GameSettings.NEVIT.get().huntingTime().toSeconds();
    }

    private static int huntingSecondsOf(Player player) {
        return NevitProgress.KEY.require(player).huntingSeconds();
    }

    private static int pointsOf(Player player) {
        return NevitProgress.KEY.require(player).points();
    }

    private static void setHuntingSeconds(Player player, int seconds) {
        change(player, progress -> progress.huntingSeconds(seconds));
    }

    private static void setBlessingSeconds(Player player, int seconds) {
        change(player, progress -> progress.blessingSeconds(seconds));
    }

    private static void change(Player player, UnaryOperator<NevitProgress.NevitProgressBuilder> change) {
        NevitProgress.KEY.attach(
                player,
                change.apply(NevitProgress.KEY.require(player).toBuilder()).build());
    }

    private static int percentOf(Player player) {
        return (int) ((100.0 / GameSettings.NEVIT.get().pointsNeeded()) * pointsOf(player));
    }

    private static void showHunt(Player player, boolean paused) {
        show(player, new NevitHuntShown(huntingSecondsOf(player), paused));
    }

    private static void tell(Player player, MessageKey message) {
        show(player, MessageShown.of(message));
    }

    private static void show(Player player, ViewEvent event) {
        player.getPort().emit(event);
    }

    /**
     * Nevit has blessed the player: the vitality counts as full and grows with every kill, and a death costs no experience.
     * The end comes while the player exists; a logout keeps the time that is left.
     */
    record NevitBlessing(ScheduledFuture<?> end) {}

    /**
     * The hunting time of the player runs: from the first experience outside a peace zone to the next tick, which lasts as
     * long as the player exists.
     */
    private record NevitHunt(ScheduledFuture<?> tick) {}
}
