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
import app.l2nx.highfive.data.xml.FishingMonstersData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.fishing.view.FishFought;
import app.l2nx.highfive.fishing.view.FishFought.Action;
import app.l2nx.highfive.fishing.view.FishFought.Outcome;
import app.l2nx.highfive.fishing.view.FishHooked;
import app.l2nx.highfive.fishing.view.FishHooked.Difficulty;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.fishing.Fish;
import app.l2nx.highfive.mechanics.fishing.FishingMonster;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/** The fight with a hooked fish: it is caught at no health and gets away at twice its health or when the time is up. */
public final class FishFights {
    static final ComponentKey<FishFight> FISH_FIGHT = ComponentKey.of(FishFight.class);

    private static final int BEGINNER_GRADE = 0;
    private static final int UPPER_GRADE = 2;

    private static final Spawns SPAWNS = new Spawns();

    private FishFights() {}

    /**
     * Only while a fish is hooked.
     * @param penalty what the damage has lost to a skill far above the fishing expertise
     */
    public static void pump(Player player, int damage, int penalty) {
        act(player, Action.PUMPING, damage, penalty);
    }

    /**
     * Only while a fish is hooked.
     * @param penalty what the damage has lost to a skill far above the fishing expertise
     */
    public static void reel(Player player, int damage, int penalty) {
        act(player, Action.REELING, damage, penalty);
    }

    static boolean isFighting(Player player) {
        return FISH_FIGHT.get(player) != null;
    }

    static void start(Player player, Fish fish, EtcItem lure) {
        // Every night lure fights like a night catch, the fish turns deceptive and reverses reeling and pumping.
        final boolean deceiver = (fish.getFishGrade() == UPPER_GRADE) || lure.isNightLure();
        final FishFight fight = new FishFight(fish, lure.getId(), deceiver);
        fight.setSecondsLeft(fish.getCombatDuration());
        fight.setHealth(fight.maxHealth());
        fight.setDeceptive(deceiver && chance(10));
        fight.setStruggling(chance(20));
        FISH_FIGHT.attach(player, fight);
        Replication.emit(
                player,
                FishHooked.builder()
                        .handle(player.getObjectId())
                        .secondsLeft(fight.getSecondsLeft())
                        .health(fight.getHealth())
                        .struggling(fight.isStruggling())
                        .deceptive(fight.isDeceptive())
                        .difficulty(
                                deceiver
                                        ? Difficulty.UPPER
                                        : fish.getFishGrade() == BEGINNER_GRADE
                                                ? Difficulty.BEGINNER
                                                : Difficulty.NORMAL)
                        .build());
        player.getPort().emit(new MusicPlayed("SF_S_01"));
        Angling.tell(player, MessageKey.FISH_BITES);
        fight.setTick(WorldPartition.loop().scheduleAtFixedRate(() -> tick(player, fight), 1, 1, TimeUnit.SECONDS));
    }

    static void stop(Player player) {
        final FishFight fight = FISH_FIGHT.get(player);
        if (fight != null) {
            fight.getTick().cancel(false);
            FISH_FIGHT.detach(player);
        }
    }

    private static void tick(Player player, FishFight fight) {
        if (fight.getHealth() >= (fight.maxHealth() * 2)) {
            Angling.tell(player, MessageKey.FISH_STOLE_THE_BAIT);
            Angling.endFishing(player, false);
        } else if (fight.getSecondsLeft() <= 0) {
            Angling.tell(player, MessageKey.FISH_SPAT_OUT_THE_HOOK);
            Angling.endFishing(player, false);
        } else {
            fight.setSecondsLeft(fight.getSecondsLeft() - 1);
            if (fight.isStruggling()) {
                fight.setHealth(fight.getHealth() + (int) fight.getFish().getHpRegen());
            }
            changeMood(fight);
            player.getPort().emit(state(player, fight).build());
        }
    }

    private static void changeMood(FishFight fight) {
        if (!fight.isOddSecond()) {
            if (chance(30)) {
                fight.setStruggling(!fight.isStruggling());
            }
            if (fight.isDeceiver() && chance(10)) {
                fight.setDeceptive(!fight.isDeceptive());
            }
        }
        fight.setOddSecond(!fight.isOddSecond());
    }

    private static void act(Player player, Action action, int damage, int penalty) {
        final FishFight fight = FISH_FIGHT.get(player);
        final boolean reeling = action == Action.REELING;
        final Outcome outcome;
        if (chance(9)) {
            outcome = null;
            Angling.tell(player, MessageKey.FISH_RESISTS);
        } else if ((reeling == fight.isStruggling()) != fight.isDeceptive()) {
            outcome = Outcome.HURT;
            fight.setHealth(Math.max(0, fight.getHealth() - damage));
            tell(player, reeling ? MessageKey.REELING_HURTS_FISH : MessageKey.PUMPING_HURTS_FISH, damage);
            if (penalty > 0) {
                tell(player, reeling ? MessageKey.REELING_PENALTY : MessageKey.PUMPING_PENALTY, penalty);
            }
        } else {
            outcome = Outcome.HEALED;
            fight.setHealth(fight.getHealth() + damage);
            tell(player, reeling ? MessageKey.REELING_HEALS_FISH : MessageKey.PUMPING_HEALS_FISH, damage);
        }
        Replication.emit(
                player,
                state(player, fight)
                        .action(action)
                        .outcome(outcome)
                        .penalty(penalty)
                        .build());
        if (fight.getHealth() > (fight.maxHealth() * 2)) {
            Angling.endFishing(player, false);
        } else if (fight.getHealth() == 0) {
            win(player, fight);
        }
    }

    private static void win(Player player, FishFight fight) {
        // No monster of the sea is meant for the lowest levels.
        final FishingMonster monster = FishingMonstersData.getInstance().getFishingMonster(player.getLevel());
        if ((monster != null) && (ClockBridge.random().nextInt(100) <= monster.getProbability())) {
            Angling.tell(player, MessageKey.FISHED_UP_A_MONSTER);
            final Npc spawned = SPAWNS.spawn(monster.getFishingMonsterId(), player.getLocation());
            spawned.setTarget(player);
        } else {
            Angling.tell(player, MessageKey.FISH_CAUGHT);
            Items.grant(ItemProcessType.PICKUP, player, fight.getFish().getItemId(), 1, null);
            FishingChampionshipManager.getInstance().newFish(player, fight.getLureId());
        }
        Angling.endFishing(player, true);
    }

    private static FishFought.FishFoughtBuilder state(Player player, FishFight fight) {
        return FishFought.builder()
                .handle(player.getObjectId())
                .secondsLeft(fight.getSecondsLeft())
                .health(fight.getHealth())
                .struggling(fight.isStruggling())
                .deceptive(fight.isDeceptive());
    }

    private static boolean chance(int percent) {
        return ClockBridge.random().nextInt(100) >= (100 - percent);
    }

    private static void tell(Player player, MessageKey message, int value) {
        player.getPort().emit(MessageShown.of(message, new MessageParam.Numeric(value)));
    }

    /** A fish has bitten and the player fights it with pumping and reeling. */
    @Getter
    @Setter
    @RequiredArgsConstructor
    static final class FishFight {
        private final Fish fish;
        private final int lureId;
        /** It may turn deceptive during the fight. */
        private final boolean deceiver;

        private int secondsLeft;
        private int health;
        /** The fish struggles and regains health: reeling hurts it. While it rests, pumping does. */
        private boolean struggling;
        /** The fish pretends: what would hurt it heals it. */
        private boolean deceptive;
        /** Turns over every second; the mood of the fish may change only when it is not set. */
        private boolean oddSecond;
        /** Runs every second; ends with the logout at the latest. */
        private ScheduledFuture<?> tick;

        public int maxHealth() {
            return fish.getFishHp();
        }
    }
}
