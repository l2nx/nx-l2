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

import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.handler.ITargetTypeHandler;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.skill.Reach;
import java.util.ArrayList;
import java.util.List;

/**
 * @author UnAfraid
 */
public class CommandChannel implements ITargetTypeHandler {
    @Override
    public List<WorldObject> getTargetList(Skill skill, Creature creature, boolean onlyFirst, Damageable target) {
        final List<WorldObject> targetList = new ArrayList<>();
        final Player player = creature.asPlayer();
        if (player == null) {
            return targetList;
        }

        targetList.add(player);

        final int radius = skill.getAffectRange();
        final Party party = player.getParty();
        final boolean hasChannel = (party != null) && party.isInCommandChannel();
        if (Skill.addSummon(creature, player, radius, false)) {
            targetList.add(player.getSummon());
        }

        // if player in not in party
        if (party == null) {
            return targetList;
        }

        // Get all visible objects in a spherical area near the Creature
        final int limit = skill.getAffectLimit();
        final List<Player> inRange = new ArrayList<>();
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            (hasChannel ? party.getCommandChannel() : party).collectMembers(members);
            for (Player member : members) {
                if (creature == member) {
                    continue;
                }

                if (Skill.addCharacter(creature, member, radius, false)) {
                    inRange.add(member);
                }
            }
        }

        Reach.fill(targetList, creature, inRange, limit, target, _ -> true);

        return targetList;
    }

    @Override
    public Enum<TargetType> getTargetType() {
        return TargetType.COMMAND_CHANNEL;
    }
}
