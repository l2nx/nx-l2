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
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.clan.ClanGrowth;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.subclass.ClassMasterTerms.Offer;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Checks no eligibility and no quests: who may ask is up to the caller. */
@Component
@RequiredArgsConstructor
public class ClassMasterServices {
    private final Items items;

    /**
     * @param offer {@code null} for a change without a cost and rewards
     * @return {@code false} when some of the cost is missing: nothing has changed then
     */
    public boolean transfer(Player player, int classId, @Nullable Offer offer) {
        if ((offer != null) && !accept(player, offer)) {
            return false;
        }

        ClassTransfers.transfer(player, classId);
        player.broadcastUserInfo();
        return true;
    }

    private boolean accept(Player player, Offer offer) {
        if (!Items.chargeAll(ItemProcessType.FEE, player, offer.cost(), player)) {
            return false;
        }

        for (ItemHolder reward : offer.rewards()) {
            items.give(player, reward.getId(), reward.getCount());
        }
        if (offer.noble()) {
            RankChanges.setNoble(player, true);
        }
        if (offer.hero()) {
            RankChanges.setHero(player, true);
        }
        return true;
    }

    public void makeNoble(Player player) {
        RankChanges.setNoble(player, true);
        player.broadcastUserInfo();
    }

    public void raiseClan(Clan clan) {
        ClanGrowth.changeLevel(clan, clan.getLevel() + 1);
        clan.broadcastClanStatus();
    }

    public String classNameOf(int classId) {
        return ClassListData.getInstance().getClass(classId).className();
    }

    public String itemNameOf(int itemId) {
        return ItemData.getInstance().getTemplate(itemId).getName();
    }
}
