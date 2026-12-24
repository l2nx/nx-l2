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
package app.l2nx.highfive.mechanics.olympiad;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Collection;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;

/**
 * @author GodKratos, DS
 */
@Slf4j
@SingleWriter
public class OlympiadGameManager implements Runnable {

    private boolean battleStarted = false;

    private final OlympiadGameTask[] tasks;

    protected OlympiadGameManager() {
        final Collection<OlympiadStadiumZone> zones = ZoneManager.getInstance().getAllZones(OlympiadStadiumZone.class);
        if ((zones == null) || zones.isEmpty()) {
            throw new Error("No olympiad stadium zones defined !");
        }

        tasks = new OlympiadGameTask[zones.size()];
        int i = 0;
        int instanceId = 0;
        for (OlympiadStadiumZone zone : zones) {
            switch (zone.getName()) {
                case "Grassy Arena": {
                    instanceId = InstanceManager.getInstance()
                            .createDynamicInstance(147)
                            .getId();
                    break;
                }
                case "Three Bridges Arena": {
                    instanceId = InstanceManager.getInstance()
                            .createDynamicInstance(148)
                            .getId();
                    break;
                }
                case "Heros's Vestiges Arena": {
                    instanceId = InstanceManager.getInstance()
                            .createDynamicInstance(149)
                            .getId();
                    break;
                }
                case "Orbis Arena": {
                    instanceId = InstanceManager.getInstance()
                            .createDynamicInstance(150)
                            .getId();
                    break;
                }
            }

            tasks[i++] = new OlympiadGameTask(zone, instanceId);
        }

        log.info("Olympiad System: Loaded {} stadiums.", tasks.length);
    }

    protected void startBattle() {
        battleStarted = true;
    }

    protected boolean isBattleStarted() {
        WorldPartition.assertOwner();
        return battleStarted;
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (Olympiad.getInstance().isOlympiadEnd()) {
            return;
        }

        if (Olympiad.getInstance().inCompPeriod()) {
            OlympiadGameTask task;
            AbstractOlympiadGame newGame;
            final IntList readyClassed = OlympiadManager.getInstance().getReadyClassIds();
            boolean readyNonClassed = OlympiadManager.getInstance().hasEnoughRegisteredNonClassed();
            boolean readyTeams = OlympiadManager.getInstance().hasEnoughRegisteredTeams();
            if (!readyClassed.isEmpty() || readyNonClassed || readyTeams) {
                // set up the games queue
                for (int i = 0; i < tasks.length; i++) {
                    task = tasks[i];
                    if (!task.isRunning()) {
                        // Fair arena distribution
                        // 0,2,4,6,8.. arenas checked for classed or teams first.
                        if ((!readyClassed.isEmpty() || readyTeams) && ((i % 2) == 0)) {
                            // 0,4,8.. arenas checked for teams first
                            if (readyTeams && ((i % 4) == 0)) {
                                newGame = OlympiadGameTeams.createGame(i);
                                if (newGame != null) {
                                    task.attachGame(newGame);
                                    continue;
                                }

                                readyTeams = false;
                            }

                            // if no ready teams found check for classed
                            if (!readyClassed.isEmpty()) {
                                newGame = OlympiadGameClassed.createGame(i, readyClassed);
                                if (newGame != null) {
                                    task.attachGame(newGame);
                                    continue;
                                }
                            }
                        }

                        // 1,3,5,7,9.. arenas used for non-classed.
                        // Also other arenas will be used for non-classed if no classed or teams available.
                        if (readyNonClassed) {
                            newGame = OlympiadGameNonClassed.createGame(i);
                            if (newGame != null) {
                                task.attachGame(newGame);
                                continue;
                            }

                            readyNonClassed = false;
                        }
                    }

                    // Stop generating games if no more participants.
                    if (readyClassed.isEmpty() && !readyNonClassed && !readyTeams) {
                        break;
                    }
                }
            }
        }
        // not in competition period
        else if (isAllTasksFinished()) {
            OlympiadManager.getInstance().clearRegistered();
            battleStarted = false;
            // LOGGER.log(Level.INFO, "Olympiad System: All current games finished.");
        }
    }

    public boolean isAllTasksFinished() {
        WorldPartition.assertOwner();
        for (OlympiadGameTask task : tasks) {
            if (task.isRunning()) {
                return false;
            }
        }

        return true;
    }

    public OlympiadGameTask getOlympiadTask(int id) {
        WorldPartition.assertOwner();
        return (id < 0) || (id >= tasks.length) ? null : tasks[id];
    }

    boolean isInAMatch(int noble) {
        return Stream.of(tasks)
                .map(OlympiadGameTask::getGame)
                .anyMatch(game -> (game != null) && game.containsParticipant(noble));
    }

    public int getNumberOfStadiums() {
        WorldPartition.assertOwner();
        return tasks.length;
    }

    public void notifyCompetitorDamage(Player player, int damage) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        final int id = OlympiadMatches.idOf(player);
        if ((id < 0) || (id >= tasks.length)) {
            return;
        }

        final AbstractOlympiadGame game = tasks[id].getGame();
        if (game != null) {
            game.addDamage(player, damage);
        }
    }

    public static OlympiadGameManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final OlympiadGameManager INSTANCE = new OlympiadGameManager();
    }
}
