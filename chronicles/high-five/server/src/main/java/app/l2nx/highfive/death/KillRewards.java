/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
