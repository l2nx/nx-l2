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
package app.l2nx.highfive.scripts.handlers.items;

import app.l2nx.highfive.combat.Resurrections;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;

/**
 * Charm Of Courage Handler
 * @author Zealar
 */
public class CharmOfCourage implements IItemHandler {
    @Override
    public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
        if (!playable.isPlayer()) {
            return false;
        }

        final Player player = playable.asPlayer();
        int level = player.getLevel();
        final int itemLevel = item.getTemplate().getCrystalType().getLevel();
        if (level < 20) {
            level = 0;
        } else if (level < 40) {
            level = 1;
        } else if (level < 52) {
            level = 2;
        } else if (level < 61) {
            level = 3;
        } else if (level < 76) {
            level = 4;
        } else {
            level = 5;
        }

        if (itemLevel < level) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            sm.item(item.getId());
            player.tell(sm.build());
            return false;
        }

        if (ItemTransfers.take(ItemProcessType.NONE, player, item, 1, null)) {
            Resurrections.takeCharm(player);
            player.getPort().emit(StatusIconsShown.of(player));
            return true;
        }

        return false;
    }
}
