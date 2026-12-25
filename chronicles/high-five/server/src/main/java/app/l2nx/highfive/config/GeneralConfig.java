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
package app.l2nx.highfive.config;

import java.util.function.IntPredicate;
import lombok.extern.slf4j.Slf4j;

/**
 * This class loads all the general related configurations.
 * @author Mobius
 */
@Slf4j
public class GeneralConfig {

    private static final String GENERAL_CONFIG_FILE = "./config/General.ini";

    public static boolean ALT_ITEM_AUCTION_ENABLED;
    public static int ALT_ITEM_AUCTION_EXPIRED_AFTER;
    public static long ALT_ITEM_AUCTION_TIME_EXTENDS_ON_BID;
    public static int RIFT_MIN_PARTY_SIZE;
    public static int RIFT_MAX_JUMPS;
    public static int RIFT_SPAWN_DELAY;
    public static int RIFT_AUTO_JUMPS_TIME_MIN;
    public static int RIFT_AUTO_JUMPS_TIME_MAX;
    public static float RIFT_BOSS_ROOM_TIME_MUTIPLY;
    public static int RIFT_ENTER_COST_RECRUIT;
    public static int RIFT_ENTER_COST_SOLDIER;
    public static int RIFT_ENTER_COST_OFFICER;
    public static int RIFT_ENTER_COST_CAPTAIN;
    public static int RIFT_ENTER_COST_COMMANDER;
    public static int RIFT_ENTER_COST_HERO;
    public static int BOOKMARK_CONSUME_ITEM_ID;
    public static int ALT_BIRTHDAY_GIFT;
    public static String ALT_BIRTHDAY_MAIL_SUBJECT;
    public static String ALT_BIRTHDAY_MAIL_TEXT;
    public static boolean ENABLE_BLOCK_CHECKER_EVENT;
    public static int MIN_BLOCK_CHECKER_TEAM_MEMBERS;
    public static boolean HBCE_FAIR_PLAY;
    public static boolean HELLBOUND_WITHOUT_QUEST;
    public static int NORMAL_ENCHANT_COST_MULTIPLIER;
    public static int SAFE_ENCHANT_COST_MULTIPLIER;
    public static boolean BOTREPORT_ENABLE;
    public static String[] BOTREPORT_RESETPOINT_HOUR;
    public static long BOTREPORT_REPORT_DELAY;
    public static boolean BOTREPORT_ALLOW_REPORTS_FROM_SAME_CLAN_MEMBERS;
    public static boolean ENABLE_PRIME_SHOP;
    public static int PRIME_SHOP_ITEM_ID;

    /** Runs once item templates are loaded; fails startup when the birthday gift names none. */
    public static void checkBirthdayGift(IntPredicate itemTemplateExists) {
        if (!itemTemplateExists.test(ALT_BIRTHDAY_GIFT)) {
            throw new IllegalStateException("Config 'AltBirthdayGift' in file '" + GENERAL_CONFIG_FILE
                    + "' names no item template: " + ALT_BIRTHDAY_GIFT);
        }
    }

    public static void load() {
        final ConfigReader config = new ConfigReader(GENERAL_CONFIG_FILE);
        ALT_ITEM_AUCTION_ENABLED = config.getBoolean("AltItemAuctionEnabled", true);
        ALT_ITEM_AUCTION_EXPIRED_AFTER = config.getInt("AltItemAuctionExpiredAfter", 14);
        ALT_ITEM_AUCTION_TIME_EXTENDS_ON_BID = config.getInt("AltItemAuctionTimeExtendsOnBid", 0) * 1000;
        RIFT_MIN_PARTY_SIZE = config.getInt("RiftMinPartySize", 5);
        RIFT_MAX_JUMPS = config.getInt("MaxRiftJumps", 4);
        RIFT_SPAWN_DELAY = config.getInt("RiftSpawnDelay", 10000);
        RIFT_AUTO_JUMPS_TIME_MIN = config.getInt("AutoJumpsDelayMin", 480);
        RIFT_AUTO_JUMPS_TIME_MAX = config.getInt("AutoJumpsDelayMax", 600);
        RIFT_BOSS_ROOM_TIME_MUTIPLY = config.getFloat("BossRoomTimeMultiply", 1.5f);
        RIFT_ENTER_COST_RECRUIT = config.getInt("RecruitCost", 18);
        RIFT_ENTER_COST_SOLDIER = config.getInt("SoldierCost", 21);
        RIFT_ENTER_COST_OFFICER = config.getInt("OfficerCost", 24);
        RIFT_ENTER_COST_CAPTAIN = config.getInt("CaptainCost", 27);
        RIFT_ENTER_COST_COMMANDER = config.getInt("CommanderCost", 30);
        RIFT_ENTER_COST_HERO = config.getInt("HeroCost", 33);
        BOOKMARK_CONSUME_ITEM_ID = config.getInt("BookmarkConsumeItemId", -1);
        ALT_BIRTHDAY_GIFT = config.getInt("AltBirthdayGift", 22187);
        ALT_BIRTHDAY_MAIL_SUBJECT = config.getNonBlankString("AltBirthdayMailSubject", "Happy Birthday!");
        ALT_BIRTHDAY_MAIL_TEXT = config.getString(
                "AltBirthdayMailText",
                "Hello Adventurer!! Seeing as you're one year older now, I thought I would send you some birthday cheer :) Please find your birthday pack attached. May these gifts bring you joy and happiness on this very special day."
                        + System.lineSeparator() + System.lineSeparator() + "Sincerely, Alegria");
        ENABLE_BLOCK_CHECKER_EVENT = config.getBoolean("EnableBlockCheckerEvent", false);
        MIN_BLOCK_CHECKER_TEAM_MEMBERS = config.getInt("BlockCheckerMinTeamMembers", 2);
        if (MIN_BLOCK_CHECKER_TEAM_MEMBERS < 1) {
            MIN_BLOCK_CHECKER_TEAM_MEMBERS = 1;
        } else if (MIN_BLOCK_CHECKER_TEAM_MEMBERS > 6) {
            MIN_BLOCK_CHECKER_TEAM_MEMBERS = 6;
        }
        HBCE_FAIR_PLAY = config.getBoolean("HBCEFairPlay", false);
        HELLBOUND_WITHOUT_QUEST = config.getBoolean("HellboundWithoutQuest", false);
        NORMAL_ENCHANT_COST_MULTIPLIER = config.getInt("NormalEnchantCostMultipiler", 1);
        SAFE_ENCHANT_COST_MULTIPLIER = config.getInt("SafeEnchantCostMultipiler", 5);
        BOTREPORT_ENABLE = config.getBoolean("EnableBotReportButton", false);
        BOTREPORT_RESETPOINT_HOUR =
                config.getString("BotReportPointsResetHour", "00:00").split(":");
        BOTREPORT_REPORT_DELAY = config.getInt("BotReportDelay", 30) * 60000;
        BOTREPORT_ALLOW_REPORTS_FROM_SAME_CLAN_MEMBERS = config.getBoolean("AllowReportsFromSameClanMembers", false);
        ENABLE_PRIME_SHOP = config.getBoolean("EnablePrimeShop", false);
        PRIME_SHOP_ITEM_ID = config.getInt("PrimeShopItemId", -1);
    }
}
