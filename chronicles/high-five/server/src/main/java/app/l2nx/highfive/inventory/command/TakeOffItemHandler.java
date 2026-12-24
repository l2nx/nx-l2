/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.WornItems;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.siege.CombatFlags;
import org.springframework.stereotype.Component;

@Component
class TakeOffItemHandler implements ContextCommandHandler<Player, TakeOffItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, TakeOffItem command) {
        final Item item = player.getInventory().getPaperdollItemByBodyPart(command.bodyPart());
        if (item == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        // The message names a weapon, but the client shows it for anything worn.
        if (player.isAttackingNow() || player.isCastingNow() || player.isCastingSimultaneouslyNow()) {
            player.tell(MessageKey.YOU_CANNOT_CHANGE_WEAPONS_DURING_AN_ATTACK);
            return;
        }
        if (isAmmunition(command.bodyPart(), item) || isWeaponThatStays(player, item) || isHelpless(player)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!player.getInventory().canManipulateWithItemId(item.getId())
                || (item.isWeapon() && item.getWeaponItem().isForceEquip() && !player.isGM())) {
            player.tell(MessageKey.THAT_ITEM_CANNOT_BE_TAKEN_OFF);
            return;
        }
        WornItems.takeOff(player, item);
    }

    /** Arrows and bolts leave the hand with the bow. */
    private static boolean isAmmunition(BodyPart bodyPart, Item item) {
        return (bodyPart == BodyPart.L_HAND) && (item.getTemplate() instanceof EtcItem);
    }

    private static boolean isWeaponThatStays(Player player, Item item) {
        return item.isWeapon() && (CursedHolders.isHolder(player) || CombatFlags.isHeldBy(player));
    }

    private static boolean isHelpless(Player player) {
        return player.isStunned() || player.isSleeping() || player.isParalyzed() || player.isAlikeDead();
    }
}
