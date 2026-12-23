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

import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.mechanics.skill.Skill;

/**
 * The Class ConditionChangeWeapon.
 * @author nBd
 */
public class ConditionChangeWeapon extends Condition {
    private final boolean required;

    /**
     * Instantiates a new condition change weapon.
     * @param required the required
     */
    public ConditionChangeWeapon(boolean required) {
        this.required = required;
    }

    /**
     * Test impl.
     * @return true, if successful
     */
    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        final Player player = effector.controller();
        if (player == null) {
            return false;
        }

        if (required) {
            final Weapon weaponItem = effector.getActiveWeaponItem();
            if (weaponItem == null) {
                return false;
            }

            if (weaponItem.getChangeWeaponId() == 0) {
                return false;
            }

            if (EnchantWindows.isEnchanting(player)) {
                return false;
            }
        }

        return true;
    }
}
