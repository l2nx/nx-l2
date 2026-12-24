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
package app.l2nx.highfive.scripts.handlers.bypass.npc;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.OlympiadManager;
import app.l2nx.highfive.handler.IBypassHandler;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.mechanics.olympiad.Spectators;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.view.OlympiadMatchesShown;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.scripts.ScriptText;
import lombok.extern.slf4j.Slf4j;

/**
 * @author DS
 */
@Slf4j
public class OlympiadObservation implements IBypassHandler {
    private static final String[] COMMANDS = {"watchmatch", "arenachange"};

    @Override
    public boolean onCommand(String command, Player player, Creature target) {
        try {
            final Npc olymanager = Talks.npcOf(player);
            if (command.startsWith(COMMANDS[0])) // list
            {
                if (!Olympiad.getInstance().inCompPeriod()) {
                    player.tell(MessageKey.THE_GRAND_OLYMPIAD_GAMES_ARE_NOT_CURRENTLY_IN_PROGRESS);
                    return false;
                }

                player.tell(OlympiadMatchesShown.now());
            } else {
                if ((olymanager == null) || !(olymanager instanceof OlympiadManager)) {
                    return false;
                }

                if (!Observers.isObserver(player) && !player.isInsideRadius2D(olymanager, 300)) {
                    return false;
                }

                if (app.l2nx.highfive.mechanics.olympiad.OlympiadManager.getInstance()
                        .isRegisteredInComp(player)) {
                    player.tell(
                            MessageKey
                                    .YOU_MAY_NOT_OBSERVE_A_GRAND_OLYMPIAD_GAMES_MATCH_WHILE_YOU_ARE_ON_THE_WAITING_LIST);
                    return false;
                }

                if (!Olympiad.getInstance().inCompPeriod()) {
                    player.tell(MessageKey.THE_GRAND_OLYMPIAD_GAMES_ARE_NOT_CURRENTLY_IN_PROGRESS);
                    return false;
                }

                if (EventPlayers.isRegistered(player)) {
                    player.tell(ScriptText.CANNOT_OBSERVE_IN_EVENT);
                    return false;
                }

                final int arenaId = Integer.parseInt(command.substring(12).trim());
                final OlympiadGameTask nextArena =
                        OlympiadGameManager.getInstance().getOlympiadTask(arenaId);
                if (nextArena != null) {
                    final int instanceId = OlympiadGameManager.getInstance()
                            .getOlympiadTask(arenaId)
                            .getZone()
                            .getInstanceId();
                    Spectators.enter(
                            player, nextArena.getZone().getSpectatorSpawns().get(0), arenaId, instanceId);
                }
            }

            return true;
        } catch (Exception e) {
            log.warn("Bypass failed", e);
        }

        return false;
    }

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }
}
