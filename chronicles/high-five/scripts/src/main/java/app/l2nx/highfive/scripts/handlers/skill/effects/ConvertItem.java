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
package app.l2nx.highfive.scripts.handlers.skill.effects;

import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.StatSet;
import java.util.Collection;

/**
 * Convert Item effect implementation.
 * @author Zoey76
 */
public class ConvertItem extends AbstractEffect {
    public ConvertItem(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if ((effector == null) || (effected == null) || effected.isAlikeDead() || !effected.isPlayer()) {
            return;
        }

        final Player player = effected.asPlayer();
        if (EnchantWindows.isEnchanting(player)) {
            return;
        }

        final Weapon weaponItem = player.getActiveWeaponItem();
        if (weaponItem == null) {
            return;
        }

        Item wpn = player.getInventory().getPaperdollItem(Inventory.PAPERDOLL_RHAND);
        if (wpn == null) {
            wpn = player.getInventory().getPaperdollItem(Inventory.PAPERDOLL_LHAND);
        }

        if ((wpn == null) || wpn.isAugmented() || (weaponItem.getChangeWeaponId() == 0)) {
            return;
        }

        final int newItemId = weaponItem.getChangeWeaponId();
        if (newItemId == -1) {
            return;
        }

        final int enchantLevel = wpn.getEnchantLevel();
        final Elementals elementals = wpn.hasElementals() ? wpn.getElementals()[0] : null;
        final Collection<Item> unequipped = player.getInventory()
                .unEquipItemInBodySlotAndRecord(wpn.getTemplate().getBodyPart());

        if (unequipped.isEmpty()) {
            return;
        }

        byte count = 0;
        for (Item item : unequipped) {
            if (!(item.getTemplate() instanceof Weapon)) {
                count++;
                continue;
            }

            final MessageShownBuilder sm;
            if (item.isEnchanted()) {
                sm = MessageShown.builder(MessageKey.THE_EQUIPMENT_S1_S2_HAS_BEEN_REMOVED);
                sm.number(item.getEnchantLevel());
                sm.item(item.getId());
            } else {
                sm = MessageShown.builder(MessageKey.S1_HAS_BEEN_DISARMED);
                sm.item(item.getId());
            }

            player.tell(sm.build());
        }

        if (count == unequipped.size()) {
            return;
        }

        final Item destroyItem = player.getInventory().destroyItem(ItemProcessType.TRANSFER, wpn, player, null);
        if (destroyItem == null) {
            return;
        }

        final Item newItem = player.getInventory().addItem(ItemProcessType.TRANSFER, newItemId, 1, player, destroyItem);
        if (newItem == null) {
            return;
        }

        if ((elementals != null) && (elementals.getElement() != -1) && (elementals.getValue() != -1)) {
            newItem.setElementAttr(elementals.getElement(), elementals.getValue());
        }

        newItem.setEnchantLevel(enchantLevel);
        player.getInventory().equipItem(newItem);

        final MessageShownBuilder msg;
        if (newItem.isEnchanted()) {
            msg = MessageShown.builder(MessageKey.EQUIPPED_S1_S2);
            msg.number(newItem.getEnchantLevel());
            msg.item(newItem.getId());
        } else {
            msg = MessageShown.builder(MessageKey.YOU_HAVE_EQUIPPED_YOUR_S1);
            msg.item(newItem.getId());
        }

        player.tell(msg.build());

        player.broadcastUserInfo();
    }
}
