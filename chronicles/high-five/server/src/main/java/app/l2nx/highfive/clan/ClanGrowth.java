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
package app.l2nx.highfive.clan;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.SiegeManager;
import java.util.List;

/** The level of a clan: what its leader pays for the next one, and what changes with it. */
public final class ClanGrowth {
    private ClanGrowth() {}

    /**
     * One move: what the leader pays and the reputation spent commit with the new level.
     *
     * @return whether the clan has it; the player is told why not
     */
    public static boolean raiseLevel(Player player) {
        WorldPartition.assertOwner();
        return WorldPartition.writeBehind().move(() -> raise(player));
    }

    private static boolean raise(Player player) {
        if (!player.isClanLeader()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return false;
        }
        final Clan clan = player.getClan();
        if (ClockBridge.wallMillis() < clan.getDissolvingExpiryTime()) {
            player.tell(
                    MessageKey.AS_YOU_ARE_CURRENTLY_SCHEDULE_FOR_CLAN_DISSOLUTION_YOUR_CLAN_LEVEL_CANNOT_BE_INCREASED);
            return false;
        }
        final ClanLevels.Price price = ClanLevels.getInstance().priceOf(clan.getLevel() + 1);
        if (price == null) {
            return false;
        }
        if (!mayGrow(player, clan, price) || !payItem(player, price)) {
            player.tell(MessageKey.THE_CONDITIONS_NECESSARY_TO_INCREASE_THE_CLAN_S_LEVEL_HAVE_NOT_BEEN_MET);
            return false;
        }
        if (price.sp() > 0) {
            player.setSp(player.getSp() - price.sp());
            player.tell(MessageShown.builder(MessageKey.YOUR_SP_HAS_DECREASED_BY_S1)
                    .number(price.sp())
                    .build());
        }
        if (price.reputation() > 0) {
            clan.takeReputationScore(price.reputation());
            player.tell(MessageShown.builder(MessageKey.S1_POINTS_HAVE_BEEN_DEDUCTED_FROM_THE_CLAN_S_REPUTATION_SCORE)
                    .number(price.reputation())
                    .build());
        }
        player.updateUserInfo();
        player.getInventory().show(false);
        changeLevel(clan, clan.getLevel() + 1);
        return true;
    }

    private static boolean mayGrow(Player leader, Clan clan, ClanLevels.Price price) {
        return (leader.getSp() >= price.sp())
                && (clan.getReputationScore() >= price.reputation())
                && (clan.getMembersCount() >= price.members())
                && (!price.territory() || ownsATerritory(clan));
    }

    private static boolean ownsATerritory(Clan clan) {
        return TerritoryWarManager.getInstance().getAllTerritories().stream()
                .anyMatch(territory -> territory.getOwnerClan() == clan);
    }

    private static boolean payItem(Player leader, ClanLevels.Price price) {
        return (price.item() == null)
                || Items.chargeAll(ItemProcessType.FEE, leader, List.of(price.item()), leader.getTarget());
    }

    /** Without a price, also downwards. */
    public static void changeLevel(Clan clan, int level) {
        WorldPartition.assertOwner();
        if (level == clan.getLevel()) {
            return;
        }
        final boolean raised = level > clan.getLevel();
        clan.setLevel(level);
        WorldPartition.writeBehind().join(clan.getPersistentId());
        clan.setRank(ClanTable.getInstance().getClanRank(clan));

        final Player leader = clan.getLeaderPlayer();
        if (leader != null) {
            final SiegeManager sieges = SiegeManager.getInstance();
            if (sieges.hasSiegeSkills(clan)) {
                sieges.addSiegeSkills(leader);
            } else {
                sieges.removeSiegeSkills(leader);
            }
            if (raised && (level > 4)) {
                leader.tell(
                        MessageKey.NOW_THAT_YOUR_CLAN_LEVEL_IS_ABOVE_LEVEL_5_IT_CAN_ACCUMULATE_CLAN_REPUTATION_POINTS);
            }
        }

        ClanSkillGrants.refresh(clan);
        clan.broadcastToOnlineMembers(
                raised
                        ? MessageShown.of(MessageKey.YOUR_CLAN_S_LEVEL_HAS_INCREASED)
                        : ServerTextShown.builder(ServerText.CLAN_LEVEL_LOWERED)
                                .number(level)
                                .build());
        ClanWindows.tellChanged(clan);
    }
}
