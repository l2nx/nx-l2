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

import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.PetItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.PacketLimit;

/**
 * @author HorridoJoho, UnAfraid
 */
public class SummonItems extends ItemSkillsTemplate {
    @Override
    public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
        if (!playable.isPlayer()) {
            playable.tell(MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
            return false;
        }

        if (EventPlayers.isOn(playable)) {
            return false;
        }

        final Player player = playable.asPlayer();
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.SUMMON_BY_ITEM)
                || BlockChecker.isPlaying(player)
                || Observers.isObserver(player)
                || player.isAllSkillsDisabled()
                || player.isCastingNow()) {
            return false;
        }

        if (Seats.isSitting(player)) {
            player.tell(MessageKey.YOU_CANNOT_MOVE_WHILE_SITTING);
            return false;
        }

        if (player.hasSummon() || player.isMounted()) {
            player.tell(MessageKey.YOU_ALREADY_HAVE_A_PET);
            return false;
        }

        if (player.isAttackingNow() || player.isInCombat()) {
            player.tell(MessageKey.YOU_CANNOT_SUMMON_DURING_COMBAT);
            return false;
        }

        if (Exchanges.isOpen(player) || PrivateStores.isOpen(player)) {
            player.tell(MessageKey.YOU_CANNOT_SUMMON_DURING_A_TRADE_OR_WHILE_USING_A_PRIVATE_STORE);
            return false;
        }

        final PetData petData = PetDataTable.getInstance().getPetDataByItemId(item.getId());
        if ((petData == null) || (petData.getNpcId() == -1)) {
            return false;
        }

        player.addScript(new PetItemHolder(item));
        return super.onItemUse(playable, item, forceUse);
    }
}
