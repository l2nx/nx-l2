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
package app.l2nx.highfive.death;

import app.l2nx.highfive.config.custom.PvpRewardItemConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;

/** What the server gives for killing a player, or a fake one. */
public final class KillRewards {
    private KillRewards() {}

    public static void give(Player killer, Creature victim, boolean pk) {
        final boolean wanted = pk ? PvpRewardItemConfig.REWARD_PK_ITEM : PvpRewardItemConfig.REWARD_PVP_ITEM;
        if (!wanted
                || (PvpRewardItemConfig.DISABLE_REWARDS_IN_INSTANCES && (victim.getInstanceId() != 0))
                || (PvpRewardItemConfig.DISABLE_REWARDS_IN_PVP_ZONES && victim.isInsideZone(ZoneId.PVP))) {
            return;
        }

        final int itemId = pk ? PvpRewardItemConfig.REWARD_PK_ITEM_ID : PvpRewardItemConfig.REWARD_PVP_ITEM_ID;
        final long count = pk ? PvpRewardItemConfig.REWARD_PK_ITEM_AMOUNT : PvpRewardItemConfig.REWARD_PVP_ITEM_AMOUNT;
        if (pk ? PvpRewardItemConfig.REWARD_PK_ITEM_MESSAGE : PvpRewardItemConfig.REWARD_PVP_ITEM_MESSAGE) {
            Items.grant(ItemProcessType.REWARD, killer, itemId, count, victim);
        } else {
            ItemTransfers.give(ItemProcessType.REWARD, killer, itemId, count, victim);
        }
    }
}
