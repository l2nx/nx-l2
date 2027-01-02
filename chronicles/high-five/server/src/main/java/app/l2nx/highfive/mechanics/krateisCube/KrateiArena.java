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
package app.l2nx.highfive.mechanics.krateisCube;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.character.view.PcCafePointsShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.KrateisMatchManager;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.managers.games.KrateisCubeManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.minigame.view.MatchLeft;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchPointsShown;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shop.Points;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * @author LordWinter
 */
@SingleWriter
public class KrateiArena {
    private static final Spawns SPAWNS = new Spawns();

    private static final Comparator<KrateiCubePlayer> BY_POINTS_DESCENDING =
            Comparator.comparingInt(KrateiCubePlayer::getPoints).reversed();

    private final int id;
    private final int minLevel;
    private final int maxLevel;
    private final int minPlayers;
    private final int maxPlayers;
    private KrateisMatchManager manager = null;
    private final Set<Player> registered = new LinkedHashSet<>();

    private final Map<Player, KrateiCubePlayer> players = new LinkedHashMap<>();
    private final List<Skill> buffList = new ArrayList<>();
    private final List<Door> doorListA = new ArrayList<>();
    private final List<Door> doorListB = new ArrayList<>();
    private final List<Location> waitLoc = new ArrayList<>();
    private final List<Location> battleLoc = new ArrayList<>();
    private final List<Location> watcherLoc = new ArrayList<>();
    private final List<KrateisReward> rewards = new ArrayList<>();
    private final List<Npc> watchers = new ArrayList<>();
    private StatSet params;

    private ScheduledFuture<?> eventTask = null;
    private ScheduledFuture<?> timeTask = null;
    private ScheduledFuture<?> watcherTask = null;
    private ScheduledFuture<?> doorTask = null;

    private boolean doorsRotation = false;
    private boolean watcherRotation = false;
    private boolean battleNow = false;
    private boolean activeNow = false;

    public KrateiArena(int id, int manager, int minLevel, int maxLevel, int minPlayers, int maxPlayers) {
        this.id = id;
        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
        this.minPlayers = minPlayers;
        this.maxPlayers = maxPlayers;
        rewards.clear();

        final Spawn spawn = SpawnTable.getInstance().getAnySpawn(manager);
        if (spawn != null) {
            this.manager = (KrateisMatchManager) spawn.getLastSpawn();
            this.manager.setArenaId(getId());
        }
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public int getMinLevel() {
        WorldPartition.assertOwner();
        return minLevel;
    }

    public int getMaxLevel() {
        WorldPartition.assertOwner();
        return maxLevel;
    }

    public KrateisMatchManager getManager() {
        WorldPartition.assertOwner();
        return manager;
    }

    public List<Skill> getBuffList() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableList(buffList);
    }

    public List<Door> getDoorListA() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableList(doorListA);
    }

    public List<Door> getDoorListB() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableList(doorListB);
    }

    public List<Location> getWaitLoc() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableList(waitLoc);
    }

    public List<Location> getBattleLoc() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableList(battleLoc);
    }

    public List<Location> getWatcherLoc() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableList(watcherLoc);
    }

    public StatSet getParams() {
        WorldPartition.assertOwner();
        return params;
    }

    public boolean isBattleNow() {
        WorldPartition.assertOwner();
        return battleNow;
    }

    public boolean isActiveNow() {
        WorldPartition.assertOwner();
        return activeNow;
    }

    public void setReward(KrateisReward ucReward) {
        WorldPartition.assertOwner();
        rewards.add(ucReward);
    }

    public void addBuff(Skill skill) {
        WorldPartition.assertOwner();
        buffList.add(skill);
    }

    public void addDoorA(Door door) {
        WorldPartition.assertOwner();
        doorListA.add(door);
    }

    public void addDoorB(Door door) {
        WorldPartition.assertOwner();
        doorListB.add(door);
    }

    public void addWaitLoc(Location loc) {
        WorldPartition.assertOwner();
        waitLoc.add(loc);
    }

    public void addBattleLoc(Location loc) {
        WorldPartition.assertOwner();
        battleLoc.add(loc);
    }

    public void addWatcherLoc(Location loc) {
        WorldPartition.assertOwner();
        watcherLoc.add(loc);
    }

    public void addParam(StatSet params) {
        WorldPartition.assertOwner();
        this.params = params;
    }

    /** @return {@code false} if the player is in an arena already or the next match is full */
    public boolean addRegisterPlayer(Player player) {
        WorldPartition.assertOwner();
        if ((KrateiCube.arenaOf(player) != null) || (registered.size() >= maxPlayers)) {
            return false;
        }

        registered.add(player);
        KrateiCube.enter(player, this);
        return true;
    }

    public boolean removePlayer(Player player) {
        WorldPartition.assertOwner();
        if (registered.remove(player) || (players.remove(player) != null)) {
            KrateiCube.leave(player);
            RestartPoints.reopen(player);
            return true;
        }

        return false;
    }

    public boolean isPlaying(Player player) {
        WorldPartition.assertOwner();
        return players.containsKey(player);
    }

    /**
     * Once {@code minPlayers} have registered, drops those far from the manager and makes players of the rest.
     *
     * @return whether there is a match, which takes two near; without one the rest stay registered
     */
    public boolean gather(Npc entranceManager) {
        WorldPartition.assertOwner();
        if (registered.size() < minPlayers) {
            return false;
        }

        final int range = GameSettings.PARTY.get().range();
        try (ScratchBuffers.Snapshot<Player> candidates = ScratchBuffers.snapshot(registered)) {
            for (Player player : candidates) {
                if (!player.isInsideRadius3D(entranceManager, range)) {
                    removePlayer(player);
                }
            }
        }

        if (registered.size() < 2) {
            return false;
        }

        registered.forEach(player -> players.put(player, new KrateiCubePlayer(player)));
        registered.clear();
        battleNow = true;
        moveEverybody(this::teleportToWaitingRoom);
        waitTimeInfo();
        return true;
    }

    /** The match begins for everybody at once, when the last one is in the arena. */
    public void startEvent() {
        WorldPartition.assertOwner();
        final MatchScoresShown scores = MatchScoresShown.of(MatchPhase.GOES_ON, getParticipants());
        moveEverybody(player -> teleportToArena(player, scores));
        MassWork.run(Kind.CROWD, this::begin);
    }

    private void begin() {
        if (eventTask != null) {
            eventTask.cancel(false);
        }

        if (timeTask != null) {
            timeTask.cancel(false);
        }

        if (watcherTask != null) {
            watcherTask.cancel(false);
        }

        if (doorTask != null) {
            doorTask.cancel(false);
        }

        doorsRotation = true;
        changeDoorStatus();

        if (!getWatcherLoc().isEmpty()) {
            for (Location loc : getWatcherLoc()) {
                if (loc != null) {
                    final Npc npc = SPAWNS.spawn(18601, loc);
                    npc.disableCoreAI(true);
                    npc.setImmobilized(true);
                    watchers.add(npc);
                }
            }

            watcherRotation = true;
        }

        final long time = 1200000;
        eventTask = WorldPartition.loop().schedule(this::endEvent, time, TimeUnit.MILLISECONDS);
        timeTask = WorldPartition.loop().schedule(this::timeLeftInfo, time - 11000, TimeUnit.MILLISECONDS);
        watcherTask = WorldPartition.loop()
                .schedule(
                        this::changeWatchers, getParams().getInt("watcherRotationTime") * 1000, TimeUnit.MILLISECONDS);
        activeNow = true;
    }

    public void endEvent() {
        WorldPartition.assertOwner();
        if (eventTask != null) {
            eventTask.cancel(true);
            eventTask = null;
        }

        if (watcherTask != null) {
            watcherTask.cancel(true);
            watcherTask = null;
        }

        if (doorTask != null) {
            doorTask.cancel(true);
            doorTask = null;
        }

        watcherRotation = false;
        changeDoorsStatus(getDoorListA(), false);
        changeDoorsStatus(getDoorListB(), false);

        if (!watchers.isEmpty()) {
            for (Npc npc : watchers) {
                if (npc != null) {
                    npc.deleteMe();
                }
            }

            watchers.clear();
        }

        final Map<Player, Integer> ranking = getParticipants();
        players.clear();
        battleNow = false;
        activeNow = false;
        KrateisCubeManager.getInstance().setIsActivate(false);

        // Before anybody is moved: who registers for the next match while waiting for the way out stays registered.
        ranking.keySet().forEach(KrateiCube::leave);
        final MatchScoresShown scores = MatchScoresShown.of(MatchPhase.BEGINS, ranking);
        dueTo(ranking).forEach((player, due) -> {
            // Not the player's piece: finish() at death would move them out still alive, leaving the body unraised.
            MassWork.run(Kind.CROWD, () -> moveOut(player, scores));
            if (due > 0) {
                MassWork.run(Kind.CROWD, player, () -> reward(player, due));
            }
        });
    }

    private void moveOut(Player player, MatchScoresShown scores) {
        if (!player.isOnline()) {
            return;
        }

        respawnEffects(player);
        player.teleToLocation(-70381, -70937, -1428, 0, true);
        player.tell(MatchLeft.INSTANCE);
        RestartPoints.reopen(player);
        player.tell(scores);
    }

    private void changeWatchers() {
        if (watcherTask != null) {
            watcherTask.cancel(true);
            watcherTask = null;
        }

        if (!watchers.isEmpty()) {
            for (Npc npc : watchers) {
                if (npc != null) {
                    npc.deleteMe();
                }
            }

            watchers.clear();
        }

        if (!getWatcherLoc().isEmpty()) {
            for (Location loc : getWatcherLoc()) {
                if (loc != null) {
                    final Npc npc = SPAWNS.spawn(watcherRotation ? 18602 : 18601, loc);
                    npc.disableCoreAI(true);
                    npc.setImmobilized(true);
                    watchers.add(npc);
                }
            }
        }

        if (watcherRotation) {
            watcherRotation = false;
        } else {
            watcherRotation = true;
        }

        watcherTask = WorldPartition.loop()
                .schedule(
                        this::changeWatchers, getParams().getInt("watcherRotationTime") * 1000, TimeUnit.MILLISECONDS);
    }

    // The sort is stable, so ties keep the order of registration.
    private Map<Player, Integer> getParticipants() {
        final Map<Player, Integer> participants = new LinkedHashMap<>();
        try (ScratchBuffers.Snapshot<KrateiCubePlayer> ranked = ScratchBuffers.snapshot(players.values())) {
            ranked.sort(BY_POINTS_DESCENDING);
            for (KrateiCubePlayer ranking : ranked) {
                participants.put(ranking.getPlayer(), ranking.getPoints());
            }
        }

        return participants;
    }

    private void moveEverybody(Consumer<Player> move) {
        try (ScratchBuffers.Snapshot<Player> participants = ScratchBuffers.snapshot(players.keySet())) {
            for (Player player : participants) {
                // Not the player's piece: a death would run it before its turn.
                MassWork.run(Kind.CROWD, () -> {
                    if (isPlaying(player)) {
                        move.accept(player);
                    }
                });
            }
        }
    }

    private void teleportToArena(Player player, MatchScoresShown scores) {
        player.teleToLocation(
                getBattleLoc().get(ClockBridge.random().nextInt(getBattleLoc().size())), true);
        addEffects(player);
        player.tell(new MatchPointsShown(getPoints(player)));
        player.tell(scores);
        RestartPoints.close(player);
    }

    private void teleportToWaitingRoom(Player player) {
        player.teleToLocation(
                getWaitLoc().get(ClockBridge.random().nextInt(getWaitLoc().size())), true);
    }

    private void changeDoorStatus() {
        if (doorTask != null) {
            doorTask.cancel(false);
        }

        if (doorsRotation) {
            doorsRotation = false;
        } else {
            doorsRotation = true;
        }

        if (!getDoorListA().isEmpty() && !getDoorListB().isEmpty()) {
            final List<Door> doorsA = (doorsRotation) ? getDoorListA() : getDoorListB();
            final List<Door> doorsB = (doorsRotation) ? getDoorListB() : getDoorListA();
            changeDoorsStatus(doorsA, true);
            changeDoorsStatus(doorsB, false);
        }

        doorTask = WorldPartition.loop()
                .schedule(this::changeDoorStatus, getParams().getInt("doorRotationTime") * 1000, TimeUnit.MILLISECONDS);
    }

    private void changeDoorsStatus(List<Door> doors, boolean isOpen) {
        for (Door door : doors) {
            if (door != null) {
                if (isOpen) {
                    Doors.open(door);
                } else {
                    Doors.close(door);
                }
            }
        }
    }

    public void addEffects(Player player) {
        WorldPartition.assertOwner();
        Health.fill(player);
        if (player.getSummon() != null) {
            Health.fill(player.getSummon());
        }

        if (!getBuffList().isEmpty()) {
            for (Skill skill : getBuffList()) {
                if (skill != null) {
                    skill.applyEffects(player, player);
                    if (player.getSummon() != null) {
                        skill.applyEffects(player.getSummon(), player.getSummon());
                    }
                }
            }
        }

        player.broadcastUserInfo();

        if (player.getSummon() != null) {
            player.getSummon().broadcastInfo();
        }
    }

    private void removeAllEffects(Player player) {
        player.getEffectList().stopAllEffects();
        player.stopAllEffects();
        if (player.getSummon() != null) {
            player.getSummon().stopAllEffects();
        }

        player.broadcastUserInfo();

        if (player.getSummon() != null) {
            player.getSummon().broadcastInfo();
        }
    }

    private void respawnEffects(Player player) {
        removeAllEffects(player);

        if (player.isDead()) {
            player.doRevive(100.);
        }

        player.broadcastStatusUpdate();
        player.broadcastUserInfo();
    }

    private Map<Player, Integer> dueTo(Map<Player, Integer> ranking) {
        final Map<Player, Integer> due = new LinkedHashMap<>();
        double share = 0.05;
        int position = 0;
        for (Map.Entry<Player, Integer> ranked : ranking.entrySet()) {
            position++;
            final int points = ranked.getValue();
            int count = 0;
            if (points >= getParams().getInt("minPoints")) {
                count = (int) (points * share * (1.0 + ((ranking.size() / position) * 0.04)));
                share -= 0.0016;
            }

            due.put(ranked.getKey(), count);
        }

        return due;
    }

    private void reward(Player player, int due) {
        player.addExpAndSp(
                due * getParams().getInt("expModifier"), due * getParams().getInt("spModifier"));
        for (KrateisReward reward : rewards) {
            give(player, reward.id(), reward.allowMidifier() ? due : reward.amount());
        }
    }

    private static void give(Player player, int rewardId, long amount) {
        switch (Points.of(rewardId)) {
            case PC_CAFE -> givePcCafePoints(player, amount);
            case CLAN_REPUTATION -> {
                if (player.getClan() != null) {
                    player.getClan().addReputationScore((int) amount);
                }
            }
            case FAME -> {
                Fame.set(player, (int) (Fame.of(player) + amount));
                player.tell(MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_REPUTATION)
                        .number((int) amount)
                        .build());
                player.updateUserInfo();
            }
            case null -> Items.grant(ItemProcessType.REWARD, player, rewardId, amount, player);
        }
    }

    private static void givePcCafePoints(Player player, long amount) {
        final int before = PcCafePoints.of(player);
        final int given = (int) Math.min(amount, GameSettings.PC_CAFE.get().mostPoints() - before);
        player.tell(MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_PC_CAFE_POINTS)
                .number(given)
                .build());
        PcCafePoints.set(player, before + given);
        player.tell(new PcCafePointsShown(PcCafePoints.of(player), given, 1));
    }

    /** Counts only while the match runs: the monsters of the arena are there all the time. */
    public void addPoints(Player player, boolean isPlayer) {
        WorldPartition.assertOwner();
        final KrateiCubePlayer krateiPlayer = players.get(player);
        if (activeNow && (krateiPlayer != null)) {
            krateiPlayer.addPoints(krateiPlayer.getPoints()
                    + (isPlayer
                            ? getParams().getInt("pointPerPlayer")
                            : getParams().getInt("pointPerMob")));
            krateiPlayer.getPlayer().tell(new MatchPointsShown(krateiPlayer.getPoints()));

            final MatchScoresShown scores = MatchScoresShown.of(MatchPhase.GOES_ON, getParticipants());
            try (ScratchBuffers.Snapshot<Player> participants = ScratchBuffers.snapshot(players.keySet())) {
                Replication.tell(participants, scores);
            }
        }
    }

    public int getPoints(Player player) {
        WorldPartition.assertOwner();
        int kills = 0;
        final KrateiCubePlayer pl = players.get(player);
        if (pl != null) {
            kills = pl.getPoints();
        }

        return kills;
    }

    private void timeLeftInfo() {
        if (timeTask != null) {
            timeTask.cancel(true);
            timeTask = null;
        }

        if (!players.isEmpty()) {
            WorldPartition.loop().schedule(new MessageTask(10, 1), 0, TimeUnit.MILLISECONDS);
        }
    }

    private void waitTimeInfo() {
        WorldPartition.loop().schedule(new MessageTask(10, 0), 0, TimeUnit.MILLISECONDS);
    }

    @SingleWriter
    private class MessageTask implements Runnable {
        private int time;
        private final int type;

        private MessageTask(int time, int type) {
            this.time = time;
            this.type = type;
        }

        @Override
        public void run() {
            WorldPartition.assertOwner();
            if (!players.isEmpty() && (time > 0)) {
                MessageShownBuilder msg = null;
                switch (type) {
                    case 0: {
                        msg = MessageShown.builder(MessageKey.THE_MATCH_WILL_START_IN_S1_SECOND_S)
                                .number(time);
                        break;
                    }
                    case 1: {
                        msg = MessageShown.builder(MessageKey.THE_GAME_WILL_END_IN_S1_SECOND_S_2)
                                .number(time);
                        break;
                    }
                }

                if (msg != null) {
                    try (ScratchBuffers.Snapshot<Player> participants = ScratchBuffers.snapshot(players.keySet())) {
                        Replication.tell(participants, msg.build());
                    }
                }

                time--;
                if (time > 0) {
                    WorldPartition.loop().schedule(new MessageTask(time, type), 1000, TimeUnit.MILLISECONDS);
                }
            }
        }
    }

    public void setRespawnTask(Player player) {
        WorldPartition.assertOwner();
        if (player != null) {
            WorldPartition.loop()
                    .schedule(new RespawnTask(player, getParams().getInt("respawnTime")), 0, TimeUnit.MILLISECONDS);
        }
    }

    @SingleWriter
    private class RespawnTask implements Runnable {
        private final Player player;
        private int time;

        public RespawnTask(Player player, int time) {
            this.player = player;
            this.time = time;
        }

        @Override
        public void run() {
            WorldPartition.assertOwner();
            if (battleNow && players.containsKey(player) && (time > 0)) {
                player.tell(MessageShown.builder(
                                MessageKey.RESURRECTION_WILL_TAKE_PLACE_IN_THE_WAITING_ROOM_AFTER_S1_SECONDS)
                        .number(time)
                        .build());
                time--;
                if (time > 0) {
                    WorldPartition.loop().schedule(new RespawnTask(player, time), 1000, TimeUnit.MILLISECONDS);
                } else {
                    respawnEffects(player);
                    teleportToWaitingRoom(player);
                }
            }
        }
    }
}
