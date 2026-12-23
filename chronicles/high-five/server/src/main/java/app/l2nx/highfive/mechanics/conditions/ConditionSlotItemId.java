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
 * The Class ConditionSlotItemId.
 * @author mkizub
 */
public class ConditionSlotItemId extends ConditionInventory {
    private final int itemId;
    private final int enchantLevel;

    /**
     * Instantiates a new condition slot item id.
     * @param slot the slot
     * @param itemId the item id
     * @param enchantLevel the enchant level
     */
    public ConditionSlotItemId(int slot, int itemId, int enchantLevel) {
        super(slot);
        this.itemId = itemId;
        this.enchantLevel = enchantLevel;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        if ((effector == null) || !effector.isPlayer()) {
            return false;
        }

        final Item itemSlot = effector.getInventory().getPaperdollItem(slot);
        if (itemSlot == null) {
            return itemId == 0;
        }

        return (itemSlot.getId() == itemId) && (itemSlot.getEnchantLevel() >= enchantLevel);
    }
}
