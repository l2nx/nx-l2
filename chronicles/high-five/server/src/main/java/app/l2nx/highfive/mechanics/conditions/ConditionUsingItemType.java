/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.mechanics.conditions;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.mechanics.skill.Skill;

/**
 * The Class ConditionUsingItemType.
 * @author mkizub, naker
 */
public class ConditionUsingItemType extends Condition {
    private final boolean armor;
    private final int mask;

    /**
     * Instantiates a new condition using item type.
     * @param mask the mask
     */
    public ConditionUsingItemType(int mask) {
        this.mask = mask;
        armor = (this.mask & (ArmorType.MAGIC.mask() | ArmorType.LIGHT.mask() | ArmorType.HEAVY.mask())) != 0;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        if (effector == null) {
            return false;
        }

        if (!effector.isPlayer()) {
            return !armor && ((mask & effector.getAttackType().mask()) != 0);
        }

        final Inventory inv = effector.getInventory();
        if (armor) {
            final Item chest = inv.getPaperdollItem(Inventory.PAPERDOLL_CHEST);
            final Item legs = inv.getPaperdollItem(Inventory.PAPERDOLL_LEGS);
            if ((chest == null) && (legs == null)) {
                return (ArmorType.NONE.mask() & mask) == ArmorType.NONE.mask();
            }

            if (chest != null) {
                if (legs == null) {
                    final BodyPart chestBodyPart = chest.getTemplate().getBodyPart();
                    if (chestBodyPart == BodyPart.FULL_ARMOR) {
                        final int chestMask = chest.getTemplate().getItemMask();
                        return (mask & chestMask) != 0;
                    }

                    return (ArmorType.NONE.mask() & mask) == ArmorType.NONE.mask();
                }

                final int chestMask = chest.getTemplate().getItemMask();
                final int legMask = legs.getTemplate().getItemMask();
                if (chestMask == legMask) {
                    return (mask & chestMask) != 0;
                }

                return (ArmorType.NONE.mask() & mask) == ArmorType.NONE.mask();
            }
        }

        return (mask & inv.getWearedMask()) != 0;
    }
}
