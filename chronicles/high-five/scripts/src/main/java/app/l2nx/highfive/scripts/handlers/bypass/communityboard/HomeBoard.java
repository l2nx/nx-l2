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
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.communityboard.BoardAccess;
import app.l2nx.highfive.communityboard.BoardFavorites;
import app.l2nx.highfive.communityboard.CommunityBoardSettings.Custom;
import app.l2nx.highfive.communityboard.CommunityBoardSettings.Teleports;
import app.l2nx.highfive.communityboard.view.BoardClosed;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.handler.IParseBoardHandler;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.skill.ClassSkills;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * Home board.
 * @author Zoey76, Mobius
 */
@Slf4j
public class HomeBoard implements IParseBoardHandler {
    private static final DateTimeFormatter PREMIUM_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private static final String NAVIGATION_PATH = "data/html/CommunityBoard/Custom/navigation.html";

    private static final String[] COMMANDS = {
        "_bbshome",
        "_bbstop",
        "_bbspremium",
        "_bbsexcmultisell",
        "_bbsmultisell",
        "_bbssell",
        "_bbsteleport",
        "_bbsbuff",
        "_bbsheal",
        "_bbsdelevel",
    };

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }

    @Override
    public boolean onCommand(String command, Player player) {
        final boolean service = isService(command);
        if (service && !offers(command)) {
            return false;
        }

        final TextKey refusal = BoardAccess.refusal(player, service);
        if (refusal != null) {
            player.tell(refusal);
            return false;
        }

        String returnHtml = null;
        String navigation = null;

        if (GameSettings.COMMUNITY_BOARD.get().custom().enabled()) {
            navigation = HtmCache.getInstance().getHtm(player, NAVIGATION_PATH);
        }

        if (command.equals("_bbshome") || command.equals("_bbstop")) {
            final String customPath =
                    GameSettings.COMMUNITY_BOARD.get().custom().enabled() ? "Custom/" : "";
            CommunityBoardHandler.getInstance().addBypass(player, "Home", command);
            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/" + customPath + "home.html");
            if (!GameSettings.COMMUNITY_BOARD.get().custom().enabled()) {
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
            final String customPath =
                    GameSettings.COMMUNITY_BOARD.get().custom().enabled() ? "Custom/" : "";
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
                            () -> Multisells.getInstance().open(null, player, multisellId, false),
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
                            () -> Multisells.getInstance().open(null, player, multisellId, true),
                            100,
                            TimeUnit.MILLISECONDS);
        } else if (command.startsWith("_bbssell")) {
            final String page = command.replace("_bbssell;", "");
            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/" + page + ".html");
            WorldPartition.loop().schedule(() -> Shops.getInstance().openOfBoard(player), 100, TimeUnit.MILLISECONDS);
        } else if (command.startsWith("_bbsteleport")) {
            final String teleBuypass = command.replace("_bbsteleport;", "");
            final Teleports teleports =
                    GameSettings.COMMUNITY_BOARD.get().custom().teleports();
            final Location place = teleports.placeOf(teleBuypass);
            if ((place != null) && pay(player, teleports.price())) {
                Cooldowns.turnSkillsOff(player);
                player.tell(BoardClosed.INSTANCE);
                SevenSignsDungeon.setInside(player, false);
                player.setInstanceId(0);
                player.teleToLocation(place, 0);
                WorldPartition.loop().schedule(() -> Cooldowns.turnSkillsOn(player), 3000, TimeUnit.MILLISECONDS);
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
                if (!GameSettings.COMMUNITY_BOARD
                                .get()
                                .custom()
                                .buffs()
                                .skills()
                                .contains(skillId)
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

            final long price =
                    (long) GameSettings.COMMUNITY_BOARD.get().custom().buffs().price() * buffs.size();
            if (pay(player, price)) {
                final Summon pet = player.getSummon();
                final List<Creature> targets = new ArrayList<>(4);
                targets.add(player);
                if (pet != null) {
                    targets.add(pet);
                }

                for (Skill skill : buffs) {
                    for (Creature target : targets) {
                        skill.applyEffects(player, target);
                        if (GameSettings.COMMUNITY_BOARD.get().custom().buffs().showsCast()) {
                            player.tell(SkillAnimationPlayed.of(
                                    player, target, skill.getId(), skill.getLevel(), skill.getHitTime()));
                        }
                    }
                }
            }

            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/" + page + ".html");
        } else if (command.startsWith("_bbsheal")) {
            final String page = command.replace("_bbsheal;", "");
            if (pay(player, GameSettings.COMMUNITY_BOARD.get().custom().heal().price())) {
                Health.fill(player);
                if (player.hasSummon()) {
                    Health.fill(player.getSummon());
                }

                player.updateUserInfo();
                player.tell(ScriptText.HEALED);
            }

            returnHtml = HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/" + page + ".html");
        } else if (command.equals("_bbsdelevel")) {
            if (player.getLevel() == 1) {
                player.tell(ScriptText.AT_MINIMUM_LEVEL);
            } else if (pay(player, CommunityBoardConfig.COMMUNITYBOARD_DELEVEL_PRICE)) {
                final int newLevel = player.getLevel() - 1;
                player.setExp(ExperienceData.getInstance().getExpForLevel(newLevel));
                player.getStat().setLevel((byte) newLevel);
                Health.fill(player);
                player.broadcastUserInfo();
                ClassSkills.lower(player); // Adjust skills according to new level.
                returnHtml =
                        HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/delevel/complete.html");
            }
        } else if (command.startsWith("_bbspremium")) {
            final String fullBypass = command.replace("_bbspremium;", "");
            final String[] buypassOptions = fullBypass.split(",");
            final int premiumDays = Integer.parseInt(buypassOptions[0]);
            if ((premiumDays >= 1) && (premiumDays <= 30) && buyPremium(player, premiumDays)) {
                returnHtml =
                        HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/Custom/premium/thankyou.html");
            }
        }

        if (returnHtml != null) {
            if (GameSettings.COMMUNITY_BOARD.get().custom().enabled()) {
                returnHtml = returnHtml.replace("%navigation%", navigation);
            }

            CommunityBoardHandler.separateAndSend(returnHtml, player);
        }

        return false;
    }

    private static boolean pay(Player player, long price) {
        return pay(player, GameSettings.COMMUNITY_BOARD.get().custom().currency(), price);
    }

    private static boolean pay(Player player, int itemTemplateId, long price) {
        final List<ItemHolder> coins = List.of(new ItemHolder(itemTemplateId, price));
        if (Items.chargeAll(ItemProcessType.FEE, player, coins, player)) {
            return true;
        }

        player.tell(ScriptText.NOT_ENOUGH_CURRENCY);
        return false;
    }

    /** One move: the coins commit with the days they buy. */
    private static boolean buyPremium(Player player, int days) {
        return WorldPartition.writeBehind().move(() -> {
            final long price =
                    (long) GameSettings.COMMUNITY_BOARD.get().custom().premium().pricePerDay() * days;
            if (!pay(
                    player,
                    GameSettings.COMMUNITY_BOARD.get().custom().premium().currency(),
                    price)) {
                return false;
            }

            PremiumManager.getInstance()
                    .addPremiumTime(
                            player.getObjectId(),
                            days,
                            TimeUnit.DAYS,
                            endsAt -> player.tell(ServerTextShown.builder(ScriptText.PREMIUM_UNTIL)
                                    .text(PREMIUM_FORMAT.format(Instant.ofEpochMilli(endsAt)
                                            .atZone(ClockBridge.wallClock().getZone())))
                                    .build()));
            return true;
        });
    }

    private static boolean isService(String command) {
        return !command.startsWith("_bbshome") && !command.startsWith("_bbstop");
    }

    private static boolean offers(String service) {
        final Custom custom = GameSettings.COMMUNITY_BOARD.get().custom();
        return custom.enabled()
                && switch (StringUtils.substringBefore(service, ";")) {
                    case "_bbspremium" ->
                        GameSettings.PREMIUM.get().enabled() && custom.premium().enabled();
                    case "_bbsexcmultisell", "_bbsmultisell", "_bbssell" -> custom.shops();
                    case "_bbsteleport" -> custom.teleports().enabled();
                    case "_bbsbuff" -> custom.buffs().enabled();
                    case "_bbsheal" -> custom.heal().enabled();
                    case "_bbsdelevel" -> CommunityBoardConfig.COMMUNITYBOARD_ENABLE_DELEVEL;
                    default -> false;
                };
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
