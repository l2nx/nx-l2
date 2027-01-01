/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.managers.games;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.action.view.ActionsListed;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.holders.player.ArenaParticipantsHolder;
import app.l2nx.highfive.entity.actor.instance.Block;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Closed;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Ended;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Points;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.PointsOfPlayer;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.trade.PrivateStores;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * @author BiggBoss
 */
@Slf4j
@SingleWriter
public class BlockCheckerManager {

    protected ArenaParticipantsHolder holder;

    protected Object2IntMap<Player> redTeamPoints = new Object2IntLinkedOpenHashMap<>();
    protected Object2IntMap<Player> blueTeamPoints = new Object2IntLinkedOpenHashMap<>();

    protected int redPoints = 15;
    protected int bluePoints = 15;

    protected int arena = -1;

    protected List<Spawn> spawns = new ArrayList<>();

    protected boolean redWinner;

    protected long starterTime;

    // Per arena: team1 X,Y, team2 X,Y, center X,Y.
    protected static final int[][] arenaCoordinates = {
        {-58368, -62745, -57751, -62131, -58053, -62417},
        {-58350, -63853, -57756, -63266, -58053, -63551},
        {-57194, -63861, -56580, -63249, -56886, -63551},
        {-57200, -62727, -56584, -62115, -56850, -62391}
    };

    private static final int Z_COORD = -2405;

    protected Set<GroundItem> drops = new ObjectLinkedOpenHashSet<>();

    protected boolean started = false;

    protected ScheduledFuture<?> task;

    // Preserve from exploit reward by logging out.
    protected boolean abnormalEnd = false;

    public BlockCheckerManager(ArenaParticipantsHolder holder, int arena) {
        this.holder = holder;
        if ((arena > -1) && (arena < 4)) {
            this.arena = arena;
        }

        for (Player player : holder.getRedPlayers()) {
            redTeamPoints.put(player, 0);
        }

        for (Player player : holder.getBluePlayers()) {
            blueTeamPoints.put(player, 0);
        }
    }

    public void updatePlayersOnStart(ArenaParticipantsHolder holder) {
        WorldPartition.assertOwner();
        this.holder = holder;
    }

    public ArenaParticipantsHolder getHolder() {
        WorldPartition.assertOwner();
        return holder;
    }

    public long getStarterTime() {
        WorldPartition.assertOwner();
        return starterTime;
    }

    public boolean isStarted() {
        WorldPartition.assertOwner();
        return started;
    }

    public int getRedPoints() {
        WorldPartition.assertOwner();
        return redPoints;
    }

    public int getBluePoints() {
        WorldPartition.assertOwner();
        return bluePoints;
    }

    public int getPlayerPoints(Player player, boolean isRed) {
        WorldPartition.assertOwner();
        if (!redTeamPoints.containsKey(player) && !blueTeamPoints.containsKey(player)) {
            return 0;
        }

        if (isRed) {
            return redTeamPoints.getInt(player);
        }

        return blueTeamPoints.getInt(player);
    }

    public void increasePlayerPoints(Player player, int team) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        if (team == 0) {
            final int points = redTeamPoints.getInt(player) + 1;
            redTeamPoints.put(player, points);
            redPoints++;
            bluePoints--;
        } else {
            final int points = blueTeamPoints.getInt(player) + 1;
            blueTeamPoints.put(player, points);
            bluePoints++;
            redPoints--;
        }
    }

    public void addNewDrop(GroundItem drop) {
        WorldPartition.assertOwner();
        drops.add(drop);
    }

    protected void broadcastRelationChanged(Player plr) {
        for (Player p : holder.getAllPlayers()) {
            RelationUpdates.tell(plr, p);
        }
    }

    public void endEventAbnormally() {
        WorldPartition.assertOwner();
        try {
            started = false;
            if (task != null) {
                task.cancel(true);
            }

            abnormalEnd = true;
            WorldPartition.loop().execute(new EndEvent());
        } catch (Exception e) {
            log.error("Could not end Block Checker event at {}", arena, e);
        }
    }

    public class StartEvent implements Runnable {
        private final Skill freeze;
        private final Skill transformationRed;
        private final Skill transformationBlue;

        public StartEvent() {
            freeze = SkillData.getInstance().getSkill(6034, 1);
            transformationRed = SkillData.getInstance().getSkill(6035, 1);
            transformationBlue = SkillData.getInstance().getSkill(6036, 1);
        }

        private void setUpPlayers() {
            redPoints = spawns.size() / 2;
            bluePoints = spawns.size() / 2;
            final Points initialPoints = new Points(300, bluePoints, redPoints);
            for (Player player : holder.getAllPlayers()) {
                if (player == null) {
                    continue;
                }

                final boolean isRed = holder.getRedPlayers().contains(player);
                player.tell(new PointsOfPlayer(initialPoints, player.getObjectId(), isRed, 0));

                player.tell(ActionCancelled.INSTANCE);

                // Waiting for the match does not keep anybody from opening one.
                if (PrivateStores.isOpen(player)) {
                    PrivateStores.close(player);
                    player.broadcastUserInfo();
                }

                // Row offset of the team's X,Y pair: team 0 -> 0, team 1 -> 2.
                final int tc = holder.getPlayerTeam(player) * 2;

                final int x = arenaCoordinates[arena][tc];
                final int y = arenaCoordinates[arena][tc + 1];
                player.teleToLocation(x, y, Z_COORD);

                if (isRed) {
                    redTeamPoints.put(player, 0);
                    Teams.set(player, Team.RED);
                } else {
                    blueTeamPoints.put(player, 0);
                    Teams.set(player, Team.BLUE);
                }

                player.stopAllEffects();

                if (player.hasSummon()) {
                    player.getSummon().unSummon(player);
                }

                freeze.applyEffects(player, player);

                if (holder.getPlayerTeam(player) == 0) {
                    transformationRed.applyEffects(player, player);
                } else {
                    transformationBlue.applyEffects(player, player);
                }

                BlockChecker.enter(player, arena);
                player.setInsideZone(ZoneId.PVP, true);

                player.tell(initialPoints);
                player.tell(Closed.INSTANCE);

                player.tell(ActionsListed.ALL);
                broadcastRelationChanged(player);
            }
        }

        @Override
        public void run() {
            if (arena == -1) {
                log.error("Could not set up the arena Id for the Block Checker event, cancelling event...");
                return;
            }

            // Whoever was the last of a team may have left since the vote.
            if ((holder.getRedTeamSize() == 0) || (holder.getBlueTeamSize() == 0)) {
                HandysBlockCheckerManager.getInstance().setArenaFree(arena);
                return;
            }

            started = true;

            WorldPartition.loop().execute(new SpawnRound(16, 1));

            setUpPlayers();

            starterTime = ClockBridge.gameMillis() + 300000;
        }
    }

    private class SpawnRound implements Runnable {
        int numOfBoxes;
        int round;

        SpawnRound(int numberOfBoxes, int round) {
            numOfBoxes = numberOfBoxes;
            this.round = round;
        }

        @Override
        public void run() {
            if (!started) {
                return;
            }

            switch (round) {
                case 1: {
                    task = WorldPartition.loop().schedule(new SpawnRound(20, 2), 60000, TimeUnit.MILLISECONDS);
                    break;
                }
                case 2: {
                    task = WorldPartition.loop().schedule(new SpawnRound(14, 3), 60000, TimeUnit.MILLISECONDS);
                    break;
                }
                case 3: {
                    task = WorldPartition.loop().schedule(new EndEvent(), 180000, TimeUnit.MILLISECONDS);
                    break;
                }
            }

            // Even counter spawns a red block, odd a blue one.
            byte random = 2;

            try {
                for (int i = 0; i < numOfBoxes; i++) {
                    final Spawn spawn = new Spawn(18672);
                    spawn.setXYZ(
                            arenaCoordinates[arena][4] + ClockBridge.random().nextInt(-400, 401),
                            arenaCoordinates[arena][5] + ClockBridge.random().nextInt(-400, 401),
                            Z_COORD);
                    spawn.setAmount(1);
                    spawn.setHeading(1);
                    spawn.setRespawnDelay(1);
                    SpawnTable.getInstance().addSpawn(spawn);
                    spawn.init();
                    final Block block = (Block) spawn.getLastSpawn();

                    block.setRed((random % 2) == 0);
                    block.disableCoreAI(true);
                    spawns.add(spawn);
                    random++;
                }
            } catch (Exception e) {
                log.warn("{}", e.getMessage());
            }

            if ((round == 1) || (round == 2)) {
                try {
                    final Spawn girlSpawn = new Spawn(18676);
                    girlSpawn.setXYZ(
                            arenaCoordinates[arena][4] + ClockBridge.random().nextInt(-400, 401),
                            arenaCoordinates[arena][5] + ClockBridge.random().nextInt(-400, 401),
                            Z_COORD);
                    girlSpawn.setAmount(1);
                    girlSpawn.setHeading(1);
                    girlSpawn.setRespawnDelay(1);
                    SpawnTable.getInstance().addSpawn(girlSpawn);
                    girlSpawn.init();

                    WorldPartition.loop().schedule(new CarryingGirlUnspawn(girlSpawn), 9000, TimeUnit.MILLISECONDS);
                } catch (Exception e) {
                    log.warn("Could not Spawn Block Checker NPCs! Wrong instance type at npc table?");
                    log.warn("{}", e.getMessage());
                }
            }

            redPoints += numOfBoxes / 2;
            bluePoints += numOfBoxes / 2;
            holder.tell(new Points(
                    (int) ((starterTime - ClockBridge.gameMillis()) / 1000), getBluePoints(), getRedPoints()));
        }
    }

    private class CarryingGirlUnspawn implements Runnable {
        private final Spawn spawn;

        protected CarryingGirlUnspawn(Spawn spawn) {
            this.spawn = spawn;
        }

        @Override
        public void run() {
            if (spawn == null) {
                log.warn("HBCE: Block Carrying Girl is null");
                return;
            }

            SpawnTable.getInstance().removeSpawn(spawn);
            spawn.stopRespawn();
            spawn.getLastSpawn().deleteMe();
        }
    }

    protected class EndEvent implements Runnable {
        private void clearMe() {
            HandysBlockCheckerManager.getInstance().clearPaticipantQueueByArenaId(arena);
            holder.clearPlayers();
            blueTeamPoints.clear();
            redTeamPoints.clear();
            HandysBlockCheckerManager.getInstance().setArenaFree(arena);

            for (Spawn spawn : spawns) {
                spawn.stopRespawn();
                spawn.getLastSpawn().deleteMe();
                SpawnTable.getInstance().removeSpawn(spawn);
            }

            spawns.clear();

            for (GroundItem drop : drops) {
                // The same item may have been taken and laid down again since.
                if ((World.findObject(drop.getObjectId()) instanceof GroundItem lying)
                        && (lying.item() == drop.item())) {
                    lying.decayMe();
                }
            }

            drops.clear();
        }

        private void rewardPlayers() {
            if (redPoints == bluePoints) {
                return;
            }

            redWinner = redPoints > bluePoints;
            if (redWinner) {
                rewardAsWinner(true);
                rewardAsLooser(false);
                final MessageShownBuilder msg = MessageShown.builder(MessageKey.THE_C1_TEAM_HAS_WON);
                msg.text("Red Team");
                holder.tell(msg.build());
            } else if (bluePoints > redPoints) {
                rewardAsWinner(false);
                rewardAsLooser(true);
                final MessageShownBuilder msg = MessageShown.builder(MessageKey.THE_C1_TEAM_HAS_WON);
                msg.text("Blue Team");
                holder.tell(msg.build());
            } else {
                rewardAsLooser(true);
                rewardAsLooser(false);
            }
        }

        /** Players with 10+ points get 2 coins; the top scorer gets 8 more and the runner-up 5. */
        private void rewardAsWinner(boolean isRed) {
            final Object2IntMap<Player> tempPoints = isRed ? redTeamPoints : blueTeamPoints;

            try (Snapshot<Player> players = ScratchBuffers.snapshot(tempPoints.keySet())) {
                for (Player player : players) {
                    if (tempPoints.getInt(player) >= 10) {
                        Items.grant(ItemProcessType.QUEST, player, 13067, 2, player);
                    } else {
                        tempPoints.removeInt(player);
                    }
                }
            }

            int first = 0;
            int second = 0;
            Player winner1 = null;
            Player winner2 = null;
            for (Object2IntMap.Entry<Player> entry : tempPoints.object2IntEntrySet()) {
                final Player pc = entry.getKey();
                final int pcPoints = entry.getIntValue();
                if (pcPoints > first) {
                    second = first;
                    winner2 = winner1;

                    first = pcPoints;
                    winner1 = pc;
                } else if (pcPoints > second) {
                    second = pcPoints;
                    winner2 = pc;
                }
            }

            if (winner1 != null) {
                Items.grant(ItemProcessType.QUEST, winner1, 13067, 8, winner1);
            }

            if (winner2 != null) {
                Items.grant(ItemProcessType.QUEST, winner2, 13067, 5, winner2);
            }
        }

        private void rewardAsLooser(boolean isRed) {
            final Object2IntMap<Player> tempPoints = isRed ? redTeamPoints : blueTeamPoints;

            try (Snapshot<Player> players = ScratchBuffers.snapshot(tempPoints.keySet())) {
                for (Player player : players) {
                    if (tempPoints.getInt(player) >= 10) {
                        Items.grant(ItemProcessType.QUEST, player, 13067, 2, player);
                    }
                }
            }
        }

        private void setPlayersBack() {
            final Ended end = new Ended(redWinner);
            for (Player player : holder.getAllPlayers()) {
                if (player == null) {
                    continue;
                }

                player.stopAllEffects();

                Teams.set(player, Team.NONE);

                BlockChecker.leave(player);

                Transformations.end(player);

                final PlayerInventory inv = player.getInventory();
                for (int itemId : new int[] {13787, 13788}) {
                    ItemTransfers.take(
                            ItemProcessType.DESTROY, player, itemId, inv.getInventoryItemCount(itemId, 0), player);
                }

                broadcastRelationChanged(player);

                player.teleToLocation(-57478, -60367, -2370);
                player.setInsideZone(ZoneId.PVP, false);

                player.tell(end);
                player.broadcastUserInfo();
            }
        }

        @Override
        public void run() {
            if (!abnormalEnd) {
                rewardPlayers();
            }

            setPlayersBack();
            clearMe();
            started = false;
            abnormalEnd = false;
        }
    }
}
