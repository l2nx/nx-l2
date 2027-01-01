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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.holders.player.ArenaParticipantsHolder;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Joined;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Left;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Member;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.TeamChanged;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.teleport.ReturnPlace;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.concurrent.TimeUnit;

/**
 * This class manage the player add/remove, team change and event arena status,<br>
 * as the clearance of the participants list or liberate the arena.
 * @author BiggBoss
 */
@SingleWriter
public class HandysBlockCheckerManager {
    private final ArenaParticipantsHolder[] arenaPlayers = new ArenaParticipantsHolder[4];

    private final IntSet[] arenaVotes = {
        new IntOpenHashSet(), new IntOpenHashSet(), new IntOpenHashSet(), new IntOpenHashSet()
    };

    private final boolean[] arenaStatus = new boolean[4];

    private final IntSet registrationPenalty = new IntOpenHashSet();

    public boolean isParticipant(Player player, int arena) {
        WorldPartition.assertOwner();
        return (arena >= 0)
                && (arena < arenaPlayers.length)
                && (arenaPlayers[arena] != null)
                && (arenaPlayers[arena].getPlayerTeam(player) >= 0);
    }

    /** The player waits for the match of an arena or plays in it. */
    public boolean isRegistered(Player player) {
        WorldPartition.assertOwner();
        for (int arena = 0; arena < arenaPlayers.length; arena++) {
            if (isParticipant(player, arena)) {
                return true;
            }
        }
        return false;
    }

    public int votes(int arena) {
        WorldPartition.assertOwner();
        return arenaVotes[arena].size();
    }

    /** A participant votes once to start the match. */
    public void vote(Player player, int arena) {
        WorldPartition.assertOwner();
        if (arenaIsBeingUsed(arena)) {
            return;
        }

        arenaVotes[arena].add(player.getObjectId());
        beginByMajority(arena);
    }

    /** More than a half of those who wait start the match. Without one of the teams it does not begin, and all vote anew. */
    private void beginByMajority(int arena) {
        final ArenaParticipantsHolder holder = arenaPlayers[arena];
        if (arenaVotes[arena].size() <= (holder.getAllPlayers().size() / 2)) {
            return;
        }

        clearArenaVotes(arena);
        if ((holder.getBlueTeamSize() == 0) || (holder.getRedTeamSize() == 0)) {
            return;
        }

        if (GameSettings.BLOCK_CHECKER.get().fair()) {
            holder.checkAndShuffle();
        }

        WorldPartition.loop().execute(holder.getEvent().new StartEvent());
        // From now on, not from the start itself: until then another majority would begin a second match.
        setArenaBeingUsed(arena);
    }

    public void clearArenaVotes(int arena) {
        WorldPartition.assertOwner();
        arenaVotes[arena].clear();
    }

    protected HandysBlockCheckerManager() {}

    public ArenaParticipantsHolder getHolder(int arena) {
        WorldPartition.assertOwner();
        return arenaPlayers[arena];
    }

    public void startUpParticipantsQueue() {
        WorldPartition.assertOwner();
        for (int i = 0; i < 4; ++i) {
            arenaPlayers[i] = new ArenaParticipantsHolder(i);
        }
    }

    public boolean addPlayerToArena(Player player, int arenaId) {
        WorldPartition.assertOwner();
        final ArenaParticipantsHolder holder = arenaPlayers[arenaId];

        boolean isRed;

        if (isRegistered(player)) {
            final MessageShownBuilder msg =
                    MessageShown.builder(MessageKey.C1_IS_ALREADY_REGISTERED_ON_THE_MATCH_WAITING_LIST);
            msg.text(player.getName());
            player.tell(msg.build());
            return false;
        }

        if (CursedHolders.isHolder(player)) {
            player.tell(MessageKey.YOU_CANNOT_REGISTER_WHILE_IN_POSSESSION_OF_A_CURSED_WEAPON);
            return false;
        }

        if (EventPlayers.isRegistered(player) || OlympiadMatches.isInArena(player)) {
            player.tell(ServerText.CANNOT_REGISTER_IN_OTHER_EVENT);
            return false;
        }

        if (OlympiadManager.getInstance().isRegisteredInComp(player)
                || ((player.getParty() != null) && (player.getParty().getUCState() != null))) {
            player.tell(
                    MessageKey
                            .APPLICANTS_FOR_THE_OLYMPIAD_UNDERGROUND_COLISEUM_OR_KRATEI_S_CUBE_MATCHES_CANNOT_REGISTER);
            return false;
        }

        if (registrationPenalty.contains(player.getObjectId())) {
            player.tell(MessageKey.YOU_MUST_WAIT_10_SECONDS_BEFORE_ATTEMPTING_TO_REGISTER_AGAIN);
            return false;
        }

        if (holder.getBlueTeamSize() < holder.getRedTeamSize()) {
            holder.addPlayer(player, 1);
            isRed = false;
        } else {
            holder.addPlayer(player, 0);
            isRed = true;
        }

        holder.tell(new Joined(Member.of(player), isRed));
        return true;
    }

    /** Takes the player off every list it waits on. */
    public void stopWaiting(Player player) {
        WorldPartition.assertOwner();
        for (int arena = 0; arena < arenaPlayers.length; arena++) {
            if (isParticipant(player, arena)) {
                removePlayer(player, arena, arenaPlayers[arena].getPlayerTeam(player));
            }
        }
    }

    /** Without one of its teams a match ends; a list that still waits only gets shorter. */
    public void removePlayer(Player player, int arenaId, int team) {
        WorldPartition.assertOwner();
        final ArenaParticipantsHolder holder = arenaPlayers[arenaId];
        final boolean isRed = team == 0;

        holder.removePlayer(player, team);
        arenaVotes[arenaId].remove(player.getObjectId());
        holder.tell(new Left(player.getObjectId(), isRed));

        final int teamSize = isRed ? holder.getRedTeamSize() : holder.getBlueTeamSize();
        if ((teamSize == 0) && holder.getEvent().isStarted()) {
            holder.getEvent().endEventAbnormally();
        }

        // The votes that remain can be a majority of the shorter list.
        if (!arenaIsBeingUsed(arenaId)) {
            beginByMajority(arenaId);
        }

        registrationPenalty.add(player.getObjectId());
        schedulePenaltyRemoval(player.getObjectId());
    }

    public void changePlayerToTeam(Player player, int arena) {
        WorldPartition.assertOwner();
        final ArenaParticipantsHolder holder = arenaPlayers[arena];

        final boolean isFromRed = holder.getRedPlayers().contains(player);

        if (isFromRed && (holder.getBlueTeamSize() == 6)) {
            player.tell(ServerText.TEAM_FULL);
            return;
        } else if (!isFromRed && (holder.getRedTeamSize() == 6)) {
            player.tell(ServerText.TEAM_FULL);
            return;
        }

        final int futureTeam = isFromRed ? 1 : 0;
        holder.addPlayer(player, futureTeam);

        if (isFromRed) {
            holder.removePlayer(player, 0);
        } else {
            holder.removePlayer(player, 1);
        }

        holder.tell(new TeamChanged(player.getObjectId(), isFromRed));
    }

    public void clearPaticipantQueueByArenaId(int arenaId) {
        WorldPartition.assertOwner();
        arenaPlayers[arenaId].clearPlayers();
        clearArenaVotes(arenaId);
    }

    public boolean arenaIsBeingUsed(int arenaId) {
        WorldPartition.assertOwner();
        if ((arenaId < 0) || (arenaId > 3)) {
            return false;
        }

        return arenaStatus[arenaId];
    }

    public void setArenaBeingUsed(int arenaId) {
        WorldPartition.assertOwner();
        arenaStatus[arenaId] = true;
    }

    public void setArenaFree(int arenaId) {
        WorldPartition.assertOwner();
        arenaStatus[arenaId] = false;
    }

    public void onDisconnect(Player player) {
        WorldPartition.assertOwner();
        final int arena = BlockChecker.arenaOf(player);
        final int team = getHolder(arena).getPlayerTeam(player);
        getInstance().removePlayer(player, arena, team);
        if (Teams.of(player) != Team.NONE) {
            player.stopAllEffects();

            Teams.set(player, Team.NONE);

            final PlayerInventory inv = player.getInventory();

            for (int itemId : new int[] {13787, 13788}) {
                ItemTransfers.take(
                        ItemProcessType.DESTROY, player, itemId, inv.getInventoryItemCount(itemId, 0), player);
            }

            player.setInsideZone(ZoneId.PVP, false);

            // A player who is leaving the world cannot be teleported: the next login puts the character there.
            ReturnPlace.set(player, new Location(-57478, -60367, -2370));
        }
    }

    public void removePenalty(int objectId) {
        WorldPartition.assertOwner();
        registrationPenalty.remove(objectId);
    }

    private void schedulePenaltyRemoval(int objectId) {
        WorldPartition.loop().schedule(() -> removePenalty(objectId), 10000, TimeUnit.MILLISECONDS);
    }

    public static HandysBlockCheckerManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final HandysBlockCheckerManager INSTANCE = new HandysBlockCheckerManager();
    }
}
