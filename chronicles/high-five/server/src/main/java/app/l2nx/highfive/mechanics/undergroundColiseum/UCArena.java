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
package app.l2nx.highfive.mechanics.undergroundColiseum;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.UndergroundColiseumConfig;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchRecord;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchUserDie;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class UCArena {
    private static final long MINUTES_IN_MILISECONDS = 10 * 60000;
    private static final int[] COUNTDOWN_SECONDS = {60, 30, 10, 5, 4, 3, 2, 1};

    private final int id;
    private final int minLevel;
    private final int maxLevel;
    private final UCPoint[] points = new UCPoint[4];
    private final UCTeam[] teams = new UCTeam[2];
    private Npc manager = null;
    private ScheduledFuture<?> taskFuture = null;
    private final List<UCWaiting> waitingList = new ArrayList<>();
    private final List<UCReward> rewards = new ArrayList<>();
    private boolean battleNow = false;

    public UCArena(int id, int curator, int minLevel, int maxLevel) {
        this.id = id;
        final Spawn spawn = SpawnTable.getInstance().getAnySpawn(curator);
        if (spawn != null) {
            manager = spawn.getLastSpawn();
        }

        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
        rewards.clear();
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

    public UCPoint[] getPoints() {
        WorldPartition.assertOwner();
        return points.clone();
    }

    public UCTeam[] getTeams() {
        WorldPartition.assertOwner();
        return teams.clone();
    }

    public void leavePoint(Player player) {
        WorldPartition.assertOwner();
        for (UCPoint point : points) {
            if (point.checkPlayer(player)) {
                return;
            }
        }
    }

    public UCTeam getTeam(int index) {
        WorldPartition.assertOwner();
        return teams[index];
    }

    public Npc getManager() {
        WorldPartition.assertOwner();
        return manager;
    }

    public List<UCWaiting> getWaitingList() {
        WorldPartition.assertOwner();
        return List.copyOf(waitingList);
    }

    public int getWaitingCount() {
        WorldPartition.assertOwner();
        return waitingList.size();
    }

    public void addWaiting(UCWaiting waiting) {
        WorldPartition.assertOwner();
        waitingList.add(waiting);
    }

    public void removeWaiting(UCWaiting waiting) {
        WorldPartition.assertOwner();
        waitingList.remove(waiting);
    }

    public List<UCReward> getRewards() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableList(rewards);
    }

    public boolean isBattleNow() {
        WorldPartition.assertOwner();
        return battleNow;
    }

    public void setUCPoint(int index, UCPoint point) {
        WorldPartition.assertOwner();
        if (index > 4) {
            return;
        }

        points[index] = point;
    }

    public void setUCTeam(int index, UCTeam team) {
        WorldPartition.assertOwner();
        if (index > 2) {
            return;
        }

        teams[index] = team;
    }

    public void switchStatus(boolean start) {
        WorldPartition.assertOwner();
        if ((taskFuture == null) && start) {
            runNewTask(false);
        } else {
            if (taskFuture != null) {
                taskFuture.cancel(true);
                taskFuture = null;
            }

            generateWinner();
            removeTeams();
            for (UCTeam team : teams) {
                team.cleanUp();
            }

            for (UCPoint point : points) {
                point.actionDoors(false);
                point.clearPlayers();
            }

            battleNow = false;
        }
    }

    public void runNewTask(boolean isFullTime) {
        WorldPartition.assertOwner();
        final long time = isFullTime ? MINUTES_IN_MILISECONDS : MINUTES_IN_MILISECONDS - 60000L;
        taskFuture = WorldPartition.loop().schedule(new UCRunningTask(this), time, TimeUnit.MILLISECONDS);
    }

    public void runTaskNow() {
        WorldPartition.assertOwner();
        if (taskFuture != null) {
            taskFuture.cancel(true);
            taskFuture = null;
        }

        taskFuture = WorldPartition.loop().schedule(new UCRunningTask(this), 0, TimeUnit.MILLISECONDS);
    }

    public void generateWinner() {
        WorldPartition.assertOwner();
        final UCTeam blueTeam = teams[0];
        final UCTeam redTeam = teams[1];
        UCTeam winnerTeam = null;

        if ((blueTeam.getStatus() == UCTeam.WIN) || (redTeam.getStatus() == UCTeam.WIN)) {
            winnerTeam = blueTeam.getStatus() == UCTeam.WIN ? blueTeam : redTeam;
        } else {
            if ((blueTeam.getParty() == null) && (redTeam.getParty() != null)) {
                redTeam.setStatus(UCTeam.WIN);
                winnerTeam = redTeam;
            } else if ((redTeam.getParty() == null) && (blueTeam.getParty() != null)) {
                blueTeam.setStatus(UCTeam.WIN);
                winnerTeam = blueTeam;
            } else if ((redTeam.getParty() != null) && (blueTeam.getParty() != null)) {
                if (blueTeam.getKillCount() > redTeam.getKillCount()) {
                    blueTeam.setStatus(UCTeam.WIN);
                    redTeam.setStatus(UCTeam.FAIL);
                    winnerTeam = blueTeam;
                } else if (redTeam.getKillCount() > blueTeam.getKillCount()) {
                    blueTeam.setStatus(UCTeam.FAIL);
                    redTeam.setStatus(UCTeam.WIN);
                    winnerTeam = redTeam;
                } else if (blueTeam.getKillCount() == redTeam.getKillCount()) {
                    if (blueTeam.getRegisterTime() > redTeam.getRegisterTime()) {
                        blueTeam.setStatus(UCTeam.FAIL);
                        redTeam.setStatus(UCTeam.WIN);
                        winnerTeam = redTeam;
                    } else {
                        blueTeam.setStatus(UCTeam.WIN);
                        redTeam.setStatus(UCTeam.FAIL);
                        winnerTeam = blueTeam;
                    }
                }
            }
        }

        if (winnerTeam != null) {
            broadcastRecord(ExPVPMatchRecord.FINISH, (winnerTeam.getIndex() + 1));
        } else {
            broadcastRecord(ExPVPMatchRecord.FINISH, 0);
        }

        blueTeam.setLastParty(redTeam.getParty());
        redTeam.setLastParty(blueTeam.getParty());
    }

    public void broadcastToAll(ViewEvent event) {
        WorldPartition.assertOwner();
        for (UCTeam team : teams) {
            final Party party = team.getParty();
            if (party != null) {
                party.tell(event);
            }
        }
    }

    public void broadcastToAll(ServerPacket packet) {
        WorldPartition.assertOwner();
        for (UCTeam team : teams) {
            final Party party = team.getParty();
            if (party != null) {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    packet.sendToAll(members);
                }
            }
        }
    }

    public void prepareStart() {
        WorldPartition.assertOwner();
        battleNow = true;
        countdown(0);
    }

    // Each step is a loop timer kept in taskFuture, so stopping the arena cancels the countdown too.
    private void countdown(int step) {
        final int seconds = COUNTDOWN_SECONDS[step];
        broadcastToAll(countdownMessage(seconds));
        final int nextStep = step + 1;
        final int nextSeconds = nextStep < COUNTDOWN_SECONDS.length ? COUNTDOWN_SECONDS[nextStep] : 0;
        final Runnable next = nextSeconds > 0 ? () -> countdown(nextStep) : this::startIfReady;
        taskFuture = WorldPartition.loop().schedule(next, (seconds - nextSeconds) * 1000L, TimeUnit.MILLISECONDS);
    }

    private static ScreenLineShown countdownMessage(int seconds) {
        if (seconds == 60) {
            return ScreenLineShown.of(
                    NpcStringId.MATCH_BEGINS_IN_S1_MINUTE_S_PLEASE_GATHER_AROUND_THE_ADMINISTRATOR,
                    Duration.ofSeconds(5),
                    "1");
        }

        final int showMillis = seconds >= 30 ? 5000 : seconds >= 10 ? 3000 : 1000;
        return ScreenLineShown.of(
                NpcStringId.S1_SECOND_S_REMAINING, Duration.ofMillis(showMillis), String.valueOf(seconds));
    }

    private void startIfReady() {
        boolean isValid = true;
        for (UCTeam team : teams) {
            if (team.getParty() == null) {
                isValid = false;
                continue;
            }

            if (team.getParty().getMemberCount() < UndergroundColiseumConfig.UC_PARTY_SIZE) {
                isValid = false;
                continue;
            }

            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                team.getParty().collectMembers(members);
                for (Player pl : members) {
                    if ((pl != null) && (pl.calculateDistance3D(manager) > PlayerConfig.ALT_PARTY_RANGE)) {
                        isValid = false;
                        break;
                    }
                }
            }
        }

        if (!isValid) {
            broadcastToAll(ScreenLineShown.of(
                    NpcStringId.THE_MATCH_IS_AUTOMATICALLY_CANCELED_BECAUSE_YOU_ARE_TOO_FAR_FROM_THE_ADMISSION_MANAGER,
                    Duration.ofSeconds(5)));
            for (UCTeam team : teams) {
                team.setParty(null);
                team.setRegisterTime(0);
            }

            battleNow = false;
            runNewTask(false);
            return;
        }

        runNewTask(true);
        splitMembersAndTeleport();
        startFight();
    }

    public void splitMembersAndTeleport() {
        WorldPartition.assertOwner();
        final UCPoint[] positions = points;
        for (UCPoint point : positions) {
            point.clearPlayers();
        }

        broadcastRecord(ExPVPMatchRecord.START, 0);

        for (UCTeam team : teams) {
            final Party party = team.getParty();
            if (party != null) {
                int i = 0;
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player player : members) {
                        if (player != null) {
                            UndergroundColiseum.enterPoint(player);
                            positions[i].teleportPlayer(player);
                            i++;
                            if (i >= 3) {
                                i = 0;
                            }
                        }
                    }
                }
            }
        }

        broadcastRecord(ExPVPMatchRecord.UPDATE, 0);
    }

    public void broadcastRecord(int type, int teamType) {
        WorldPartition.assertOwner();
        final ExPVPMatchRecord packet = new ExPVPMatchRecord(type, teamType, this);
        final ExPVPMatchUserDie packet2 = type == ExPVPMatchRecord.UPDATE ? new ExPVPMatchUserDie(this) : null;
        for (UCTeam team : teams) {
            final Party party = team.getParty();
            if (party != null) {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player member : members) {
                        if (member != null) {
                            member.sendPacket(packet);
                            if (packet2 != null) {
                                member.sendPacket(packet2);
                            }
                        }
                    }
                }
            }
        }
    }

    public void startFight() {
        WorldPartition.assertOwner();
        for (UCTeam team : teams) {
            team.spawnTower();
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                team.getParty().collectMembers(members);
                for (Player player : members) {
                    if (player != null) {
                        player.setTeam(team.getIndex() == 1 ? Team.BLUE : Team.RED);
                    }
                }
            }
        }
    }

    public void removeTeams() {
        WorldPartition.assertOwner();
        for (UCTeam team : teams) {
            if (team.getParty() != null) {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    team.getParty().collectMembers(members);
                    for (Player player : members) {
                        if (player == null) {
                            continue;
                        }

                        player.setTeam(Team.NONE);
                        UndergroundColiseum.leave(player);
                        if (player.isDead()) {
                            UCTeam.resPlayer(player);
                        }

                        final PlayerVariables variables = player.getVariables();
                        final String restore = variables.getString(PlayerVariables.RESTORE_LOCATION, null);
                        if (restore != null) {
                            // Left set, the next character selection would put the player back on this spot.
                            variables.remove(PlayerVariables.RESTORE_LOCATION);
                            final String[] split = restore.split(";");
                            player.teleToLocation(
                                    Integer.parseInt(split[0]),
                                    Integer.parseInt(split[1]),
                                    Integer.parseInt(split[2]),
                                    true);
                        } else {
                            player.teleToLocation(TeleportWhereType.TOWN);
                        }
                    }
                }
            }
        }
    }

    public void setIsBattleNow(boolean value) {
        WorldPartition.assertOwner();
        battleNow = value;
    }

    public void setReward(UCReward ucReward) {
        WorldPartition.assertOwner();
        rewards.add(ucReward);
    }
}
