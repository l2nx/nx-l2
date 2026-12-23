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

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.Skill;

/**
 * The Class ConditionSlotItemType.
 * @author mkizub
 */
public class ConditionSlotItemType extends ConditionInventory {
    private final int mask;

    /**
     * Instantiates a new condition slot item type.
     * @param slot the slot
     * @param mask the mask
     */
    public ConditionSlotItemType(int slot, int mask) {
        super(slot);
        this.mask = mask;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        if ((effector == null) || !effector.isPlayer()) {
            return false;
        }

        final Item itemSlot = effector.getInventory().getPaperdollItem(slot);
        if (itemSlot == null) {
            return false;
        }

        return (itemSlot.getTemplate().getItemMask() & mask) != 0;
    }
}
