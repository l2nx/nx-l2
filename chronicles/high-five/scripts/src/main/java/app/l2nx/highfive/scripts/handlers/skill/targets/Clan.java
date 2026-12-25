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
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.clan.ClanMember;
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
public class Clan implements ITargetTypeHandler {
    @Override
    public List<WorldObject> getTargetList(Skill skill, Creature creature, boolean onlyFirst, Damageable target) {
        final List<WorldObject> targetList = new ArrayList<>();
        if (creature.isPlayable()) {
            final Player player = creature.asPlayer();
            if (player == null) {
                return targetList;
            }

            if (OlympiadMatches.isInArena(player)) {
                targetList.add(player);
                return targetList;
            }

            if (onlyFirst) {
                targetList.add(player);
                return targetList;
            }

            targetList.add(player);

            final int radius = skill.getAffectRange();
            final app.l2nx.highfive.entity.clan.Clan clan = player.getClan();
            if (Skill.addSummon(creature, player, radius, false)) {
                targetList.add(player.getSummon());
            }

            if (clan != null) {
                Player obj;
                try (Snapshot<ClanMember> members = ScratchBuffers.empty()) {
                    clan.collectMembers(members);
                    for (ClanMember member : members) {
                        obj = member.getPlayer();
                        if ((obj == null) || (obj == player)) {
                            continue;
                        }

                        if (Duels.isInDuel(player)) {
                            if (!Duels.areInOneDuel(player, obj)) {
                                continue;
                            }

                            if (player.isInParty()
                                    && obj.isInParty()
                                    && (player.getParty().getLeaderObjectId()
                                            != obj.getParty().getLeaderObjectId())) {
                                continue;
                            }
                        }

                        // Don't add this target if this is a Pc->Pc pvp casting and pvp condition not met
                        if (!CastRules.mayLandOn(player, obj, skill)) {
                            continue;
                        }

                        if (EventPlayers.isOn(player)
                                && EventPlayers.isOn(obj)
                                && (Teams.of(player) != Teams.of(obj))) {
                            continue;
                        }

                        if (!onlyFirst && Skill.addSummon(creature, obj, radius, false)) {
                            targetList.add(obj.getSummon());
                        }

                        if (!Skill.addCharacter(creature, obj, radius, false)) {
                            continue;
                        }

                        targetList.add(obj);

                        if (onlyFirst) {
                            return targetList;
                        }
                    }
                }
            }
        } else if (creature.isNpc()) {
            // for buff purposes, returns friendly mobs nearby and mob itself
            targetList.add(creature);
            final Npc npc = creature.asNpc();
            if ((npc.getTemplate().getClans() == null)
                    || npc.getTemplate().getClans().isEmpty()) {
                return targetList;
            }

            Reach.fill(
                    targetList,
                    creature,
                    World.getVisibleObjectsInRange(creature, Npc.class, skill.getCastRange(), npc::isInMyClan),
                    skill.getAffectLimit(),
                    target,
                    _ -> true);
        }

        return targetList;
    }

    @Override
    public Enum<TargetType> getTargetType() {
        return TargetType.CLAN;
    }
}
