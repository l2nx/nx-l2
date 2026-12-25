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
package app.l2nx.highfive.scripts.handlers.skill.targets;

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.handler.ITargetTypeHandler;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.skill.Reach;
import app.l2nx.highfive.world.casting.CastRules;
import java.util.ArrayList;
import java.util.List;

/**
 * @author UnAfraid
 */
public class PartyClan implements ITargetTypeHandler {
    @Override
    public List<WorldObject> getTargetList(Skill skill, Creature creature, boolean onlyFirst, Damageable target) {
        final List<WorldObject> targetList = new ArrayList<>();
        final Player player = creature.asPlayer();
        if (player == null) {
            return targetList;
        }

        targetList.add(player);

        if (onlyFirst) {
            return targetList;
        }

        final int radius = skill.getAffectRange();
        final boolean hasClan = player.getClan() != null;
        final boolean hasParty = player.isInParty();
        if (Skill.addSummon(creature, player, radius, false)) {
            targetList.add(player.getSummon());
        }

        // if player in clan and not in party
        if (!(hasClan || hasParty)) {
            return targetList;
        }

        // Get all visible objects in a spherical area near the Creature
        final int limit = skill.getAffectLimit();
        final List<Creature> inRange = new ArrayList<>();
        for (Player obj : World.getVisibleObjectsInRange(creature, Player.class, radius)) {
            if (obj == null) {
                continue;
            }

            // olympiad mode - adding only own side
            if (OlympiadMatches.isInArena(player)) {
                if (!OlympiadMatches.isInArena(obj)) {
                    continue;
                }

                if (OlympiadMatches.idOf(player) != OlympiadMatches.idOf(obj)) {
                    continue;
                }

                if (OlympiadMatches.sideOf(player) != OlympiadMatches.sideOf(obj)) {
                    continue;
                }
            }

            if (Duels.isInDuel(player)) {
                if (!Duels.areInOneDuel(player, obj)) {
                    continue;
                }

                if (hasParty
                        && obj.isInParty()
                        && (player.getParty().getLeaderObjectId()
                                != obj.getParty().getLeaderObjectId())) {
                    continue;
                }
            }

            if (!((hasClan && (obj.getClanId() == player.getClanId()))
                    || (hasParty
                            && obj.isInParty()
                            && (player.getParty().getLeaderObjectId()
                                    == obj.getParty().getLeaderObjectId())))) {
                continue;
            }

            // Don't add this target if this is a Pc->Pc pvp
            // casting and pvp condition not met
            if (!CastRules.mayLandOn(player, obj, skill)) {
                continue;
            }

            if (EventPlayers.isOn(player)
                    && !EventPlayers.isSolo(player)
                    && EventPlayers.isOn(obj)
                    && (Teams.of(player) != Teams.of(obj))) {
                continue;
            }

            if (Skill.addSummon(creature, obj, radius, false)) {
                inRange.add(obj.getSummon());
            }

            if (Skill.addCharacter(creature, obj, radius, false)) {
                inRange.add(obj);
            }
        }
        Reach.fill(targetList, creature, inRange, limit, target, _ -> true);

        return targetList;
    }

    @Override
    public Enum<TargetType> getTargetType() {
        return TargetType.PARTY_CLAN;
    }
}
