/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.clan;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldPartition;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What a member brings the clan, by a deed or for a price, which is saved together with what the clan gets for it. */
@Component
@RequiredArgsConstructor
public class ClanReputation {
    private final Items items;

    /** For a deed of the clan. */
    public void award(Clan clan, int reputation) {
        clan.addReputationScore(reputation);
    }

    /** @return whether it is paid: not without a clan, and not with an item too few */
    public boolean buyWithItems(Player member, int itemId, long count, int reputation) {
        final Clan clan = member.getClan();
        if (clan == null) {
            return false;
        }
        return WorldPartition.writeBehind().move(() -> {
            if (!items.take(member, itemId, count)) {
                return false;
            }
            clan.addReputationScore(reputation);
            return true;
        });
    }

    /** @return whether it is paid: not without a clan, and not with too little fame */
    public boolean buyWithFame(Player member, int fame, int reputation) {
        final Clan clan = member.getClan();
        if ((clan == null) || (Fame.of(member) < fame)) {
            return false;
        }
        WorldPartition.writeBehind().move(() -> {
            // Fame is the character's own state, which no container change brings into the move.
            ItemHolding.link(member.getItemHolding(), null);
            Fame.set(member, Fame.of(member) - fame);
            clan.addReputationScore(reputation);
        });
        member.updateUserInfo();
        return true;
    }
}
