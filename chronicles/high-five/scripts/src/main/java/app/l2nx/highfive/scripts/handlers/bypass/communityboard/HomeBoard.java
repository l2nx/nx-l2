/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.communityboard.BoardFavorites;
import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.handler.IParseBoardHandler;
import app.l2nx.highfive.managers.PcCafePointsManager;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.protocol.p267.serverpackets.BuyList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBuySellList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MagicSkillUse;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowBoard;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

/**
 * Home board.
 * @author Zoey76, Mobius
 */
@Slf4j
public class HomeBoard implements IParseBoardHandler {
    private static final DateTimeFormatter PREMIUM_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private static final String NAVIGATION_PATH = "data/html/CommunityBoard/Custom/navigation.html";

    private static final String[] COMMANDS = {
        "_bbshome", "_bbstop",
    };

    private static final String[] CUSTOM_COMMANDS = {
        PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED && CommunityBoardConfig.COMMUNITY_PREMIUM_SYSTEM_ENABLED
                ? "_bbspremium"
                : null,
        CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS ? "_bbsexcmultisell" : null,
        CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS ? "_bbsmultisell" : null,
        CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS ? "_bbssell" : null,
        CommunityBoardConfig.COMMUNITYBOARD_ENABLE_TELEPORTS ? "_bbsteleport" : null,
        CommunityBoardConfig.COMMUNITYBOARD_ENABLE_BUFFS ? "_bbsbuff" : null,
        CommunityBoardConfig.COMMUNITYBOARD_ENABLE_HEAL ? "_bbsheal" : null,
        CommunityBoardConfig.COMMUNITYBOARD_ENABLE_DELEVEL ? "_bbsdelevel" : null
    };

    private static final BiPredicate<String, Player> COMBAT_CHECK = (command, player) -> {
        boolean commandCheck = false;
        for (String c : CUSTOM_COMMANDS) {
            if ((c != null) && command.startsWith(c)) {
                commandCheck = true;
                break;
            }
        }

        return commandCheck
                && (player.isCastingNow()
                        || player.isCastingSimultaneouslyNow()
                        || player.isInCombat()
                        || Duels.isInDuel(player)
                        || player.isInOlympiadMode()
                        || player.isInsideZone(ZoneId.SIEGE)
                        || player.isInsideZone(ZoneId.PVP)
                        || (player.getPvpFlag() > 0)
                        || player.isAlikeDead()
                        || player.isOnEvent()
                        || player.isInStoreMode());
    };

    private static final Predicate<Player> KARMA_CHECK =
            player -> CommunityBoardConfig.COMMUNITYBOARD_KARMA_DISABLED && (player.getKarma() > 0);

    @Override
    public String[] getCommandList() {
        final List<String> commands = new ArrayList<>();
        commands.addAll(Arrays.asList(COMMANDS));
        commands.addAll(Arrays.asList(CUSTOM_COMMANDS));
        return commands.stream().filter(Objects::nonNull).toArray(String[]::new);
    }

    @Override
    public boolean onCommand(String command, Player player) {
        // Old custom conditions check move to here.
        if (CommunityBoardConfig.COMMUNITYBOARD_COMBAT_DISABLED && COMBAT_CHECK.test(command, player)) {
            player.sendMessage("You can't use the Community Board right now.");
            return false;
        }

        if (KARMA_CHECK.test(player)) {
            player.sendMessage("Players with Karma cannot use the Community Board.");
            return false;
        }

        if (CommunityBoardConfig.COMMUNITYBOARD_PEACE_ONLY && !player.isInsideZone(ZoneId.PEACE)) {
            player.sendMessage("Community Board cannot be used out of peace zone.");
            return false;
        }

        String returnHtml = null;
        String navigation = null;

        if (CommunityBoardConfig.CUSTOM_CB_ENABLED) {
            navigation = HtmCache.getInstance().getHtm(player, NAVIGATION_PATH);
        }

        if (command.equals("_bbshome") || command.equals("_bbstop")) {
            final String customPath = CommunityBoardConfig.CUSTOM_CB_ENABLED ? "Custom/" : "";
            CommunityBoardHandler.getInstance().addBypass(player, "Home", command);
            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/" + customPath + "home.html");
            if (!CommunityBoardConfig.CUSTOM_CB_ENABLED) {
                final String home = returnHtml
                        .replace("%region_count%", Integer.toString(getRegionCount(player)))
                        .replace(
                                "%clan_count%",
                                Integer.toString(ClanTable.getInstance().getClanCount()));
                BoardFavorites.getInstance()
                        .count(
                                player,
                                favorites -> CommunityBoardHandler.separateAndSend(
                                        home.replace("%fav_count%", favorites.toString()), player));
                return false;
            }
        } else if (command.startsWith("_bbstop;")) {
            final String customPath = CommunityBoardConfig.CUSTOM_CB_ENABLED ? "Custom/" : "";
            final String path = command.replace("_bbstop;", "");
            if (!path.isEmpty() && path.endsWith(".html")) {
                returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/" + customPath + path);
            }
        } else if (command.startsWith("_bbsmultisell")) {
            final String fullBypass = command.replace("_bbsmultisell;", "");
            final String[] buypassOptions = fullBypass.split(",");
            final int multisellId = Integer.parseInt(buypassOptions[0]);
            final String page = buypassOptions[1];
            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/" + page + ".html");
            WorldPartition.loop()
                    .schedule(
                            () -> MultisellData.getInstance().separateAndSend(multisellId, player, null, false),
                            100,
                            TimeUnit.MILLISECONDS);
        } else if (command.startsWith("_bbsexcmultisell")) {
            final String fullBypass = command.replace("_bbsexcmultisell;", "");
            final String[] buypassOptions = fullBypass.split(",");
            final int multisellId = Integer.parseInt(buypassOptions[0]);
            final String page = buypassOptions[1];
            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/" + page + ".html");
            WorldPartition.loop()
                    .schedule(
                            () -> MultisellData.getInstance().separateAndSend(multisellId, player, null, true),
                            100,
                            TimeUnit.MILLISECONDS);
        } else if (command.startsWith("_bbssell")) {
            final String page = command.replace("_bbssell;", "");
            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/" + page + ".html");
            WorldPartition.loop()
                    .schedule(
                            () -> {
                                player.sendPacket(
                                        new BuyList(BuyListData.getInstance().getBuyList(423), player.getAdena(), 0));
                                player.sendPacket(new ExBuySellList(player, false));
                            },
                            100,
                            TimeUnit.MILLISECONDS);
        } else if (command.startsWith("_bbsteleport")) {
            final String teleBuypass = command.replace("_bbsteleport;", "");
            if (player.getInventory().getInventoryItemCount(CommunityBoardConfig.COMMUNITYBOARD_CURRENCY, -1)
                    < CommunityBoardConfig.COMMUNITYBOARD_TELEPORT_PRICE) {
                player.sendMessage("Not enough currency!");
            } else if (CommunityBoardConfig.COMMUNITY_AVAILABLE_TELEPORTS.get(teleBuypass) != null) {
                player.disableAllSkills();
                player.sendPacket(new ShowBoard());
                player.destroyItemByItemId(
                        ItemProcessType.FEE,
                        CommunityBoardConfig.COMMUNITYBOARD_CURRENCY,
                        CommunityBoardConfig.COMMUNITYBOARD_TELEPORT_PRICE,
                        player,
                        true);
                player.setIn7sDungeon(false);
                player.setInstanceId(0);
                player.teleToLocation(CommunityBoardConfig.COMMUNITY_AVAILABLE_TELEPORTS.get(teleBuypass), 0);
                WorldPartition.loop().schedule(player::enableAllSkills, 3000, TimeUnit.MILLISECONDS);
            }
        } else if (command.startsWith("_bbsbuff")) {
            final String fullBypass = command.replace("_bbsbuff;", "");
            final String[] buypassOptions = fullBypass.split(";");
            final int buffCount = buypassOptions.length - 1;
            final String page = buypassOptions[buffCount];
            final List<Skill> buffs = new ArrayList<>(buffCount);
            final Set<Integer> buffIds = new HashSet<>();
            for (int i = 0; i < buffCount; i++) {
                final String[] buff = buypassOptions[i].split(",");
                final int skillId;
                final int skillLevel;
                try {
                    skillId = Integer.parseInt(buff[0]);
                    skillLevel = Integer.parseInt(buff[1]);
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    log.warn("{} sent the board a malformed buff {}", player, buypassOptions[i]);
                    return false;
                }

                // The level comes from the client too, and a repeated buff would only multiply the price.
                if (!CommunityBoardConfig.COMMUNITY_AVAILABLE_BUFFS.contains(skillId)
                        || (skillLevel < 1)
                        || (skillLevel > SkillData.getInstance().getMaxLevel(skillId))
                        || !buffIds.add(skillId)) {
                    log.warn(
                            "{} asked the board for buff {} level {}, which it does not give",
                            player,
                            skillId,
                            skillLevel);
                    return false;
                }

                buffs.add(SkillData.getInstance().getSkill(skillId, skillLevel));
            }

            final long price = (long) CommunityBoardConfig.COMMUNITYBOARD_BUFF_PRICE * buffs.size();
            // Free buffs (the default price) destroy nothing: a zero count fails for every currency but adena.
            if ((player.getInventory().getInventoryItemCount(CommunityBoardConfig.COMMUNITYBOARD_CURRENCY, -1) < price)
                    || ((price > 0)
                            && !player.destroyItemByItemId(
                                    ItemProcessType.FEE,
                                    CommunityBoardConfig.COMMUNITYBOARD_CURRENCY,
                                    price,
                                    player,
                                    true))) {
                player.sendMessage("Not enough currency!");
            } else {
                final Summon pet = player.getSummon();
                final List<Creature> targets = new ArrayList<>(4);
                targets.add(player);
                if (pet != null) {
                    targets.add(pet);
                }

                for (Skill skill : buffs) {
                    for (Creature target : targets) {
                        skill.applyEffects(player, target);
                        if (CommunityBoardConfig.COMMUNITYBOARD_CAST_ANIMATIONS) {
                            player.sendPacket(new MagicSkillUse(
                                    player,
                                    target,
                                    skill.getId(),
                                    skill.getLevel(),
                                    skill.getHitTime(),
                                    skill.getReuseDelay()));

                            // not recommend broadcast
                            // player.broadcastPacket(new MagicSkillUse(player, target, skill.getId(), skill.getLevel(),
                            // skill.getHitTime(), skill.getReuseDelay()));
                        }
                    }
                }
            }

            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/" + page + ".html");
        } else if (command.startsWith("_bbsheal")) {
            final String page = command.replace("_bbsheal;", "");
            if (player.getInventory().getInventoryItemCount(CommunityBoardConfig.COMMUNITYBOARD_CURRENCY, -1)
                    < (CommunityBoardConfig.COMMUNITYBOARD_HEAL_PRICE)) {
                player.sendMessage("Not enough currency!");
            } else {
                player.destroyItemByItemId(
                        ItemProcessType.FEE,
                        CommunityBoardConfig.COMMUNITYBOARD_CURRENCY,
                        CommunityBoardConfig.COMMUNITYBOARD_HEAL_PRICE,
                        player,
                        true);
                player.setCurrentHp(player.getMaxHp());
                player.setCurrentMp(player.getMaxMp());
                player.setCurrentCp(player.getMaxCp());
                if (player.hasSummon()) {
                    player.getSummon().setCurrentHp(player.getSummon().getMaxHp());
                    player.getSummon().setCurrentMp(player.getSummon().getMaxMp());
                    player.getSummon().setCurrentCp(player.getSummon().getMaxCp());
                }

                player.updateUserInfo();
                player.sendMessage("You used heal!");
            }

            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/" + page + ".html");
        } else if (command.equals("_bbsdelevel")) {
            if (player.getInventory().getInventoryItemCount(CommunityBoardConfig.COMMUNITYBOARD_CURRENCY, -1)
                    < CommunityBoardConfig.COMMUNITYBOARD_DELEVEL_PRICE) {
                player.sendMessage("Not enough currency!");
            } else if (player.getLevel() == 1) {
                player.sendMessage("You are at minimum level!");
            } else {
                player.destroyItemByItemId(
                        ItemProcessType.FEE,
                        CommunityBoardConfig.COMMUNITYBOARD_CURRENCY,
                        CommunityBoardConfig.COMMUNITYBOARD_DELEVEL_PRICE,
                        player,
                        true);
                final int newLevel = player.getLevel() - 1;
                player.setExp(ExperienceData.getInstance().getExpForLevel(newLevel));
                player.getStat().setLevel((byte) newLevel);
                player.setCurrentHpMp(player.getMaxHp(), player.getMaxMp());
                player.setCurrentCp(player.getMaxCp());
                player.broadcastUserInfo();
                player.checkPlayerSkills(); // Adjust skills according to new level.
                returnHtml =
                        HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/delevel/complete.html");
            }
        } else if (command.startsWith("_bbspremium")) {
            final String fullBypass = command.replace("_bbspremium;", "");
            final String[] buypassOptions = fullBypass.split(",");
            final int premiumDays = Integer.parseInt(buypassOptions[0]);
            if ((premiumDays < 1)
                    || (premiumDays > 30)
                    || (player.getInventory().getInventoryItemCount(CommunityBoardConfig.COMMUNITY_PREMIUM_COIN_ID, -1)
                            < (CommunityBoardConfig.COMMUNITY_PREMIUM_PRICE_PER_DAY * premiumDays))) {
                player.sendMessage("Not enough currency!");
            } else {
                WorldPartition.writeBehind().move(() -> {
                    if (player.destroyItemByItemId(
                            ItemProcessType.FEE,
                            CommunityBoardConfig.COMMUNITY_PREMIUM_COIN_ID,
                            CommunityBoardConfig.COMMUNITY_PREMIUM_PRICE_PER_DAY * premiumDays,
                            player,
                            true)) {
                        PremiumManager.getInstance()
                                .addPremiumTime(
                                        player.getObjectId(),
                                        premiumDays,
                                        TimeUnit.DAYS,
                                        endsAt -> player.sendMessage("You will now have premium status until "
                                                + PREMIUM_FORMAT.format(Instant.ofEpochMilli(endsAt)
                                                        .atZone(ClockBridge.wallClock()
                                                                .getZone()))
                                                + "."));
                    }
                });
                if (PremiumSystemConfig.PC_CAFE_RETAIL_LIKE) {
                    PcCafePointsManager.getInstance().run(player);
                }

                returnHtml =
                        HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/premium/thankyou.html");
            }
        }

        if (returnHtml != null) {
            if (CommunityBoardConfig.CUSTOM_CB_ENABLED) {
                returnHtml = returnHtml.replace("%navigation%", navigation);
            }

            CommunityBoardHandler.separateAndSend(returnHtml, player);
        }

        return false;
    }

    /**
     * Gets the registered regions count for the given player.
     * @param player the player
     * @return the registered regions count
     */
    private static int getRegionCount(Player player) {
        return 0; // TODO: Implement.
    }
}
