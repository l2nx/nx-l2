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
package app.l2nx.highfive.mechanics.conditions;

import app.l2nx.highfive.clan.SocialClasses;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;

/**
 * The Class ConditionPlayerPledgeClass.
 * @author MrPoke
 */
public class ConditionPlayerPledgeClass extends Condition {
    private final int pledgeClass;

    /**
     * Instantiates a new condition player pledge class.
     * @param pledgeClass the pledge class
     */
    public ConditionPlayerPledgeClass(int pledgeClass) {
        this.pledgeClass = pledgeClass;
    }

    /**
     * Test impl.
     * @return true, if successful
     */
    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        final Player player = effector.controller();
        if ((player == null) || (player.getClan() == null)) {
            return false;
        }

        final boolean isClanLeader = player.isClanLeader();
        if ((pledgeClass == -1) && !isClanLeader) {
            return false;
        }

        return isClanLeader || (SocialClasses.of(player) >= pledgeClass);
    }
}
