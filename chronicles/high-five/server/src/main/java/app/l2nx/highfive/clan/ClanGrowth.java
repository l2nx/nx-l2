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
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import lombok.Builder;

/** The level of a clan: what its leader pays for the next one, and what changes with it. */
public final class ClanGrowth {
    private static final int BLOOD_MARK = 1419;
    private static final int SEAL_OF_ASPIRATION = 3870;
    private static final int ALLIANCE_MANIFESTO = 3874;
    private static final int BLOOD_OATH = 9910;
    private static final int BLOOD_ALLIANCE = 9911;

    /** The clan has to own a territory for the next one. */
    private static final int LAST_LEVEL_WITHOUT_A_TERRITORY = 10;

    private ClanGrowth() {}

    /** @param item {@code null} for none */
    @Builder
    private record Price(int sp, ItemHolder item, int reputation, int members) {}

    /** @return {@code null} when there is no higher level */
    private static Price priceAfter(int level) {
        return switch (level) {
            case 0 -> ofTheLeader(20_000, Inventory.ADENA_ID, 650_000);
            case 1 -> ofTheLeader(100_000, Inventory.ADENA_ID, 2_500_000);
            case 2 -> ofTheLeader(350_000, BLOOD_MARK, 1);
            case 3 -> ofTheLeader(1_000_000, ALLIANCE_MANIFESTO, 1);
            case 4 -> ofTheLeader(2_500_000, SEAL_OF_ASPIRATION, 1);
            case 5 ->
                ofTheClan(FeatureConfig.CLAN_LEVEL_6_COST, FeatureConfig.CLAN_LEVEL_6_REQUIREMENT)
                        .build();
            case 6 ->
                ofTheClan(FeatureConfig.CLAN_LEVEL_7_COST, FeatureConfig.CLAN_LEVEL_7_REQUIREMENT)
                        .build();
            case 7 ->
                ofTheClan(FeatureConfig.CLAN_LEVEL_8_COST, FeatureConfig.CLAN_LEVEL_8_REQUIREMENT)
                        .build();
            case 8 ->
                ofTheClan(FeatureConfig.CLAN_LEVEL_9_COST, FeatureConfig.CLAN_LEVEL_9_REQUIREMENT)
                        .item(new ItemHolder(BLOOD_OATH, 150))
                        .build();
            case 9 ->
                ofTheClan(FeatureConfig.CLAN_LEVEL_10_COST, FeatureConfig.CLAN_LEVEL_10_REQUIREMENT)
                        .item(new ItemHolder(BLOOD_ALLIANCE, 5))
                        .build();
            case LAST_LEVEL_WITHOUT_A_TERRITORY ->
                ofTheClan(FeatureConfig.CLAN_LEVEL_11_COST, FeatureConfig.CLAN_LEVEL_11_REQUIREMENT)
                        .build();
            default -> null;
        };
    }

    private static Price ofTheLeader(int sp, int itemTemplateId, long count) {
        return Price.builder()
                .sp(sp)
                .item(new ItemHolder(itemTemplateId, count))
                .build();
    }

    private static Price.PriceBuilder ofTheClan(int reputation, int members) {
        return Price.builder().reputation(reputation).members(members);
    }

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
        final Price price = priceAfter(clan.getLevel());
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

    private static boolean mayGrow(Player leader, Clan clan, Price price) {
        return (leader.getSp() >= price.sp())
                && (clan.getReputationScore() >= price.reputation())
                && (clan.getMembersCount() >= price.members())
                && ((clan.getLevel() != LAST_LEVEL_WITHOUT_A_TERRITORY) || ownsATerritory(clan));
    }

    private static boolean ownsATerritory(Clan clan) {
        return TerritoryWarManager.getInstance().getAllTerritories().stream()
                .anyMatch(territory -> territory.getOwnerClan() == clan);
    }

    private static boolean payItem(Player leader, Price price) {
        return (price.item() == null)
                || Items.chargeAll(ItemProcessType.FEE, leader, List.of(price.item()), leader.getTarget());
    }

    /** Without a price, also downwards. */
    public static void changeLevel(Clan clan, int level) {
        WorldPartition.assertOwner();
        clan.setLevel(level);
        WorldPartition.writeBehind().join(clan.getPersistentId());
        clan.setRank(ClanTable.getInstance().getClanRank(clan));

        final Player leader = clan.getLeaderPlayer();
        if (leader != null) {
            if (level > 4) {
                SiegeManager.getInstance().addSiegeSkills(leader);
                leader.tell(
                        MessageKey.NOW_THAT_YOUR_CLAN_LEVEL_IS_ABOVE_LEVEL_5_IT_CAN_ACCUMULATE_CLAN_REPUTATION_POINTS);
            } else {
                SiegeManager.getInstance().removeSiegeSkills(leader);
            }
        }

        ClanSkillGrants.refresh(clan);
        clan.broadcastToOnlineMembers(MessageShown.of(MessageKey.YOUR_CLAN_S_LEVEL_HAS_INCREASED));
        ClanWindows.tellChanged(clan);
    }
}
