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
package app.l2nx.highfive.fishing;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.FishData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.fishing.view.LineCast;
import app.l2nx.highfive.fishing.view.LineReeledIn;
import app.l2nx.highfive.mechanics.fishing.Fish;
import app.l2nx.highfive.mechanics.fishing.FishGroup;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import app.l2nx.highfive.world.combat.CreatureDied;
import app.l2nx.highfive.world.movement.TeleportStarted;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** A player casts a line, waits for a bite and {@linkplain FishFights fights} the fish. */
@Component
public class Angling implements PlayerLifecycle {
    static final ComponentKey<CastLine> CAST_LINE = ComponentKey.of(CastLine.class);

    private static final int FISHERMANS_POTION = 2274;
    private static final int FISHING_EXPERTISE = 1315;
    private static final int MAX_FISH_LEVEL = 27;
    private static final int FIRST_CHECK_MILLIS = 10_000;

    public static boolean isFishing(Player player) {
        return CAST_LINE.get(player) != null;
    }

    public static boolean hasHookedFish(Player player) {
        return FishFights.isFighting(player);
    }

    /** @return {@code null} while the player is not fishing */
    public static Location baitOf(Player player) {
        final CastLine line = CAST_LINE.get(player);
        return line == null ? null : line.getBait();
    }

    /** Only for a player who is not fishing. */
    public static void cast(Player player, Item lureItem, Location bait, boolean hotSprings) {
        final EtcItem lure = lureItem.getEtcItem();
        player.stopMove(null);
        player.setImmobilized(true);
        CAST_LINE.attach(player, new CastLine(bait));

        final int fishingLevel = fishingLevelOf(player);
        final int level = rollFishLevel(fishingLevel);
        final List<Fish> fishOfLevel = FishData.getInstance().getFish(level);
        if (fishOfLevel.isEmpty()) {
            player.tell(ServerText.NO_FISH_HERE);
            endFishing(player, false);
            return;
        }

        // Night lures only catch at night, ordinary lures only during the day.
        final boolean nightLure = lure.isNightLure();
        Fish biting = null;
        if (GameTimeTaskManager.getInstance().isNight() == nightLure) {
            biting = rollFish(lure, level, hotSprings);
            // Hot Springs fish start at level 20. The roll may come out one level lower, where the lure would catch
            // nothing.
            if (biting == null) {
                biting = rollFish(lure, fishingLevel, hotSprings);
            }
        }

        // Nothing will bite, but the player is not told: the wait is as long as for a fish of the level.
        final Fish fish = biting != null ? biting : fishOfLevel.getFirst().withFishGroup(FishGroup.NONE);
        tell(player, MessageKey.FISHING_LINE_CAST);
        Replication.emit(
                player,
                LineCast.builder()
                        .handle(player.getObjectId())
                        .fishGroup(fish.getFishGroup())
                        .bait(bait)
                        .nightLure(nightLure)
                        .build());
        player.getPort().emit(new MusicPlayed("SF_P_01"));
        waitForBite(player, lure, fish);
    }

    /** The player gives up, whether a fish has bitten or not. */
    public static void giveUp(Player player) {
        endFishing(player, false);
    }

    @Override
    public void leaving(Player player) {
        FishFights.stop(player);
        stopWaiting(player);
        CAST_LINE.detach(player);
    }

    @EventListener
    void on(CreatureDied death) {
        interrupt(death.creature());
    }

    @EventListener
    void on(TeleportStarted teleport) {
        interrupt(teleport.creature());
    }

    private static void interrupt(Creature creature) {
        if ((creature instanceof Player player) && isFishing(player)) {
            endFishing(player, false);
        }
    }

    static void endFishing(Player player, boolean caught) {
        final boolean hooked = hasHookedFish(player);
        FishFights.stop(player);
        stopWaiting(player);
        CAST_LINE.detach(player);
        if (!hooked) {
            tell(player, MessageKey.FISHING_BAIT_LOST);
        }
        Replication.emit(
                player,
                LineReeledIn.builder()
                        .handle(player.getObjectId())
                        .caught(caught)
                        .build());
        tell(player, MessageKey.FISHING_LINE_REELED_IN);
        player.setImmobilized(false);
    }

    static void tell(Player player, MessageKey message) {
        player.getPort().emit(MessageShown.of(message));
    }

    private static void waitForBite(Player player, EtcItem lure, Fish fish) {
        final long deadline = ClockBridge.gameMillis() + (fish.getMaxWaitSeconds() * 1_000L) + FIRST_CHECK_MILLIS;
        // Tenths of a second times percent: milliseconds.
        final int period = fish.getBiteCheckTenths() * lure.getBiteCheckPercent();
        CAST_LINE
                .require(player)
                .setBiteCheck(WorldPartition.loop()
                        .scheduleAtFixedRate(
                                () -> checkBite(player, lure, fish, deadline),
                                FIRST_CHECK_MILLIS,
                                period,
                                TimeUnit.MILLISECONDS));
    }

    private static void checkBite(Player player, EtcItem lure, Fish fish, long deadline) {
        if (ClockBridge.gameMillis() >= deadline) {
            endFishing(player, false);
        } else if ((fish.getFishGroup() != FishGroup.NONE)
                && (fish.getBiteChance() > ClockBridge.random().nextInt(100))) {
            stopWaiting(player);
            FishFights.start(player, fish, lure);
        }
    }

    private static void stopWaiting(Player player) {
        final CastLine line = CAST_LINE.get(player);
        if ((line != null) && (line.getBiteCheck() != null)) {
            line.getBiteCheck().cancel(false);
        }
    }

    /** @return {@code null} when the lure catches no fish of this level here */
    private static Fish rollFish(EtcItem lure, int level, boolean hotSprings) {
        final Map<FishGroup, Integer> weights = lure.getFishGroups();
        final List<Fish> candidates = FishData.getInstance().getFish(level).stream()
                .filter(fish -> weights.containsKey(fish.getFishGroup()))
                .filter(fish -> hotSprings || (fish.getFishGroup() != FishGroup.HS_FISH))
                .toList();
        if (candidates.isEmpty()) {
            return null;
        }

        int roll = ClockBridge.random()
                .nextInt(candidates.stream()
                        .mapToInt(fish -> weights.get(fish.getFishGroup()))
                        .sum());
        for (Fish candidate : candidates) {
            roll -= weights.get(candidate.getFishGroup());
            if (roll < 0) {
                return candidate;
            }
        }

        throw new IllegalStateException("The roll exceeds the weights of " + candidates);
    }

    private static int fishingLevelOf(Player player) {
        final BuffInfo potion = player.getEffectList().getBuffInfoBySkillId(FISHERMANS_POTION);
        return potion != null ? (int) potion.getSkill().getPower() : player.getSkillLevel(FISHING_EXPERTISE);
    }

    // 51 of 100 fish have the level of the angler, 35 are one level below, 14 one above.
    private static int rollFishLevel(int fishingLevel) {
        if (fishingLevel <= 0) {
            return 1;
        }
        final int roll = ClockBridge.random().nextInt(100);
        if (roll <= 50) {
            return fishingLevel;
        }
        return roll <= 85 ? Math.max(1, fishingLevel - 1) : Math.min(MAX_FISH_LEVEL, fishingLevel + 1);
    }

    /** The player is fishing: from the cast until the line is reeled in. */
    @Getter
    @RequiredArgsConstructor
    static final class CastLine {
        private final Location bait;

        /** Asks whether the fish bites; ends with the logout at the latest. {@code null} before the first wait. */
        @Setter
        private ScheduledFuture<?> biteCheck;
    }
}
