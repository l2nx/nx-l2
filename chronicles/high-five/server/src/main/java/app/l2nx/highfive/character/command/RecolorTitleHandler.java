/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class RecolorTitleHandler implements ContextCommandHandler<Player, RecolorTitle> {
    private static final String HANDLER_OF_THE_ITEM = "NicknameColor";

    private static final int[] COLORS = {
        0x9393FF, // Pink
        0x7C49FC, // Rose Pink
        0x97F8FC, // Lemon Yellow
        0xFA9AEE, // Lilac
        0xFF5D93, // Cobalt Violet
        0x00FCA0, // Mint Green
        0xA0A601, // Peacock Green
        0x7898AF, // Yellow Ochre
        0x486295, // Chocolate
        0x999999, // Silver
    };

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, RecolorTitle command) {
        if ((command.color() < 0) || (command.color() >= COLORS.length)) {
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(command.itemHandle());
        if ((item == null)
                || (item.getEtcItem() == null)
                || !HANDLER_OF_THE_ITEM.equalsIgnoreCase(item.getEtcItem().getHandlerName())) {
            return;
        }
        if (Items.charge(ItemProcessType.NONE, player, item, 1, null)) {
            player.setTitle(command.title());
            player.getAppearance().setTitleColor(COLORS[command.color()]);
            player.broadcastUserInfo();
        }
    }
}
