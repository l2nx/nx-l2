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
package app.l2nx.highfive.mechanics.krateisCube;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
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
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.games.KrateisCubeManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPCCafePointInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchCCMyRecord;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchCCRecord;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchCCRetire;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * @author LordWinter
 */
@SingleWriter
public class KrateiArena {
    private static final Comparator<KrateiCubePlayer> BY_POINTS_DESCENDING =
            Comparator.comparingInt(KrateiCubePlayer::getPoints).reversed();

    private final int id;
    private final int minLevel;
    private final int maxLevel;
    private final int minPlayers;
    private final int maxPlayers;
    private KrateisMatchManager manager = null;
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

    public int getMinPlayers() {
        WorldPartition.assertOwner();
        return minPlayers;
    }

    public int getMaxPlayers() {
        WorldPartition.assertOwner();
        return maxPlayers;
    }

    public KrateisMatchManager getManager() {
        WorldPartition.assertOwner();
        return manager;
    }

    public Map<Player, KrateiCubePlayer> getPlayers() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableMap(new LinkedHashMap<>(players));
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

    public List<KrateisReward> getRewards() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableList(rewards);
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

    public void setIsBattleNow(boolean value) {
        WorldPartition.assertOwner();
        battleNow = value;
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

    public boolean addRegisterPlayer(Player player) {
        WorldPartition.assertOwner();
        if (!players.containsKey(player)) {
            final KrateiCubePlayer pl = players.computeIfAbsent(player, _ -> new KrateiCubePlayer(player));
            players.put(player, pl);
            pl.setIsRegister(true);
            KrateiCube.enter(player, this);
            return true;
        }

        return false;
    }

    public boolean removePlayer(Player player) {
        WorldPartition.assertOwner();
        if (players.containsKey(player)) {
            players.remove(player);
            KrateiCube.leave(player);
            return true;
        }

        return false;
    }

    public boolean isRegisterPlayer(Player player) {
        WorldPartition.assertOwner();
        return players.containsKey(player);
    }

    public void startEvent() {
        WorldPartition.assertOwner();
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
        changeDoorStatus(true);

        if (!getWatcherLoc().isEmpty()) {
            for (Location loc : getWatcherLoc()) {
                if (loc != null) {
                    final Npc npc = Quest.addSpawn(18601, loc, false, 0);
                    npc.disableCoreAI(true);
                    npc.setImmobilized(true);
                    watchers.add(npc);
                }
            }

            watcherRotation = true;
        }

        teleportAllPlayers();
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
        changeDoorStatus(false);

        if (!watchers.isEmpty()) {
            for (Npc npc : watchers) {
                if (npc != null) {
                    npc.deleteMe();
                }
            }

            watchers.clear();
        }

        if (!players.isEmpty()) {
            try (ScratchBuffers.Snapshot<Player> participants = ScratchBuffers.snapshot(players.keySet())) {
                for (Player player : participants) {
                    removeAllEffects(player);
                    player.teleToLocation(-70381, -70937, -1428, 0, true);
                    KrateiCube.leave(player);
                    player.sendPacket(ExPVPMatchCCRetire.STATIC);
                    player.setCanRevive(true);
                }
            }

            checkRewardPlayers();
        }

        players.clear();
        battleNow = false;
        activeNow = false;
        KrateisCubeManager.getInstance().setIsActivate(false);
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
                    final Npc npc = Quest.addSpawn(watcherRotation ? 18602 : 18601, loc, false, 0);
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

    // The record packet keeps its map, so the ranking is a new map; ties keep the order of registration.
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

    private void teleportAllPlayers() {
        if (!players.isEmpty()) {
            final ExPVPMatchCCRecord p = new ExPVPMatchCCRecord(ExPVPMatchCCRecord.UPDATE, getParticipants());
            try (ScratchBuffers.Snapshot<Player> participants = ScratchBuffers.snapshot(players.keySet())) {
                for (Player player : participants) {
                    player.teleToLocation(
                            getBattleLoc()
                                    .get(ClockBridge.random()
                                            .nextInt(getBattleLoc().size())),
                            true);
                    addEffects(player);
                    player.sendPacket(new ExPVPMatchCCMyRecord(getPoints(player)));
                    player.sendPacket(p);
                    player.setCanRevive(false);
                }
            }
        }
    }

    public void teleportToBattle(Player player) {
        WorldPartition.assertOwner();
        if (player != null) {
            if (players.containsKey(player)) {
                player.teleToLocation(
                        getBattleLoc()
                                .get(ClockBridge.random().nextInt(getBattleLoc().size())),
                        true);
            }
        } else {
            try (ScratchBuffers.Snapshot<Player> participants = ScratchBuffers.snapshot(players.keySet())) {
                for (Player pl : participants) {
                    teleportToWaitingRoom(pl, false);
                }
            }
        }
    }

    public void teleportToWaitingRoom(Player player, boolean restoreEffects) {
        WorldPartition.assertOwner();
        if (players.containsKey(player)) {
            if (restoreEffects) {
                respawnEffects(player);
            }

            player.teleToLocation(
                    getWaitLoc().get(ClockBridge.random().nextInt(getWaitLoc().size())), true);
        }
    }

    private void changeDoorStatus(boolean active) {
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
            if (active) {
                changeDoorsStatus(doorsA, true);
                changeDoorsStatus(doorsB, false);
            } else {
                changeDoorsStatus(doorsA, false);
                changeDoorsStatus(doorsB, false);
            }
        }

        doorTask = WorldPartition.loop()
                .schedule(
                        () -> changeDoorStatus(active),
                        getParams().getInt("doorRotationTime") * 1000,
                        TimeUnit.MILLISECONDS);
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

    /**
     * The better the place, the more: the fraction of {@code participants / place} is cut off.
     *
     * @param share of the points, less for each rewarded player before
     */
    static int rewardedPoints(int points, double share, int participants, int place) {
        return (int) (points * share * (1.0 + ((participants / place) * 0.04)));
    }

    private void checkRewardPlayers() {
        final int participantCount = players.size();
        final Map<Player, Integer> ranking = getParticipants();
        final ExPVPMatchCCRecord p = new ExPVPMatchCCRecord(ExPVPMatchCCRecord.INITIALIZE, ranking);
        double dif = 0.05;
        int pos = 0;
        for (Player ranked : ranking.keySet()) {
            final KrateiCubePlayer pl = players.get(ranked);
            if (pl.getPlayer() != null) {
                pos++;
                pl.getPlayer().sendPacket(p);

                if (pl.getPoints() >= getParams().getInt("minPoints")) {
                    final int count = rewardedPoints(pl.getPoints(), dif, participantCount, pos);
                    dif -= 0.0016;
                    if (count > 0) {
                        final int exp = count * getParams().getInt("expModifier");
                        final int sp = count * getParams().getInt("spModifier");
                        pl.getPlayer().addExpAndSp(exp, sp);
                        if (!getRewards().isEmpty()) {
                            for (KrateisReward reward : getRewards()) {
                                if (reward != null) {
                                    long amount = reward.allowMidifier() ? count : reward.amount();
                                    if (reward.id() == -100) {
                                        if ((pl.getPlayer().getPcCafePoints() + amount)
                                                > PremiumSystemConfig.PC_CAFE_MAX_POINTS) {
                                            amount = PremiumSystemConfig.PC_CAFE_MAX_POINTS
                                                    - pl.getPlayer().getPcCafePoints();
                                        }

                                        final MessageShownBuilder sm =
                                                MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_PC_CAFE_POINTS);
                                        sm.number((int) amount);
                                        pl.getPlayer().tell(sm.build());
                                        pl.getPlayer().setPcCafePoints((int)
                                                (pl.getPlayer().getPcCafePoints() + amount));
                                        pl.getPlayer()
                                                .sendPacket(new ExPCCafePointInfo(
                                                        pl.getPlayer().getPcCafePoints(), (int) amount, 1));
                                    } else if (reward.id() == -200) {
                                        if (pl.getPlayer().getClan() != null) {
                                            pl.getPlayer().getClan().addReputationScore((int) amount);
                                        }
                                    } else if (reward.id() == -300) {
                                        pl.getPlayer()
                                                .setFame((int) (pl.getPlayer().getFame() + amount));
                                        final MessageShownBuilder sm =
                                                MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_REPUTATION);
                                        sm.number((int) amount);
                                        pl.getPlayer().tell(sm.build());
                                        pl.getPlayer().updateUserInfo();
                                    } else if (reward.id() > 0) {
                                        Items.grant(
                                                ItemProcessType.REWARD,
                                                pl.getPlayer(),
                                                reward.id(),
                                                amount,
                                                pl.getPlayer());
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public void addPoints(Player player, boolean isPlayer) {
        WorldPartition.assertOwner();
        final KrateiCubePlayer krateiPlayer = players.get(player);
        if (krateiPlayer != null) {
            krateiPlayer.addPoints(krateiPlayer.getPoints()
                    + (isPlayer
                            ? getParams().getInt("pointPerPlayer")
                            : getParams().getInt("pointPerMob")));
            krateiPlayer.getPlayer().sendPacket(new ExPVPMatchCCMyRecord(krateiPlayer.getPoints()));

            final ExPVPMatchCCRecord p = new ExPVPMatchCCRecord(ExPVPMatchCCRecord.UPDATE, getParticipants());
            try (ScratchBuffers.Snapshot<Player> participants = ScratchBuffers.snapshot(players.keySet())) {
                p.sendToAll(participants);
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

    public void waitTimeInfo() {
        WorldPartition.assertOwner();
        if (!players.isEmpty()) {
            WorldPartition.loop().schedule(new MessageTask(10, 0), 0, TimeUnit.MILLISECONDS);
        }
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
                        for (Player player : participants) {
                            player.tell(msg.build());
                        }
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
            if ((player != null) && (time > 0)) {
                player.tell(MessageShown.builder(
                                MessageKey.RESURRECTION_WILL_TAKE_PLACE_IN_THE_WAITING_ROOM_AFTER_S1_SECONDS)
                        .number(time)
                        .build());
                time--;
                if (time > 0) {
                    WorldPartition.loop().schedule(new RespawnTask(player, time), 1000, TimeUnit.MILLISECONDS);
                } else {
                    respawnEffects(player);
                    player.teleToLocation(
                            getWaitLoc()
                                    .get(ClockBridge.random()
                                            .nextInt(getWaitLoc().size())),
                            true);
                }
            }
        }
    }
}
