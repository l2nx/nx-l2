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

import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

/**
 * This class loads all the feature related configurations.
 * @author Mobius
 */
public class FeatureConfig {
    // File
    private static final String FEATURE_CONFIG_FILE = "./config/Feature.ini";

    // Constants
    public static boolean CH_BUFF_FREE;
    public static List<Integer> SIEGE_HOUR_LIST;
    public static int FS_UPDATE_FRQ;
    public static int FS_BLOOD_OATH_COUNT;
    public static int FS_MAX_SUPPLY_LEVEL;
    public static int FS_FEE_FOR_CASTLE;
    public static int FS_MAX_OWN_TIME;
    public static boolean ALT_SEVENSIGNS_OPEN_CATACUMBS;
    public static boolean ALT_SEVENSIGNS_OPEN_NECROPOLIS;
    public static boolean ALT_GAME_CASTLE_DAWN;
    public static boolean ALT_GAME_CASTLE_DUSK;
    public static int ALT_FESTIVAL_MIN_PLAYER;
    public static int ALT_MAXIMUM_PLAYER_CONTRIB;
    public static long ALT_FESTIVAL_MANAGER_START;
    public static long ALT_FESTIVAL_LENGTH;
    public static long ALT_FESTIVAL_CYCLE_LENGTH;
    public static long ALT_FESTIVAL_FIRST_SPAWN;
    public static long ALT_FESTIVAL_FIRST_SWARM;
    public static long ALT_FESTIVAL_SECOND_SPAWN;
    public static long ALT_FESTIVAL_SECOND_SWARM;
    public static long ALT_FESTIVAL_CHEST_SPAWN;
    public static double ALT_SIEGE_DAWN_GATES_PDEF_MULT;
    public static double ALT_SIEGE_DUSK_GATES_PDEF_MULT;
    public static double ALT_SIEGE_DAWN_GATES_MDEF_MULT;
    public static double ALT_SIEGE_DUSK_GATES_MDEF_MULT;
    public static boolean ALT_STRICT_SEVENSIGNS;
    public static int SSQ_DAWN_TICKET_QUANTITY;
    public static int SSQ_DAWN_TICKET_PRICE;
    public static int SSQ_DAWN_TICKET_BUNDLE;
    public static int SSQ_MANORS_AGREEMENT_ID;
    public static int SSQ_JOIN_DAWN_ADENA_FEE;
    public static int TAKE_FORT_POINTS;
    public static int LOOSE_FORT_POINTS;
    public static int TAKE_CASTLE_POINTS;
    public static int LOOSE_CASTLE_POINTS;
    public static int CASTLE_DEFENDED_POINTS;
    public static int FESTIVAL_WIN_POINTS;
    public static int HERO_POINTS;
    public static int ROYAL_GUARD_COST;
    public static int KNIGHT_UNIT_COST;
    public static int KNIGHT_REINFORCE_COST;
    public static int BALLISTA_POINTS;
    public static int BLOODALLIANCE_POINTS;
    public static int BLOODOATH_POINTS;
    public static int KNIGHTSEPAULETTE_POINTS;
    public static int REPUTATION_SCORE_PER_KILL;
    public static int JOIN_ACADEMY_MIN_REP_SCORE;
    public static int JOIN_ACADEMY_MAX_REP_SCORE;
    public static int RAID_RANKING_1ST;
    public static int RAID_RANKING_2ND;
    public static int RAID_RANKING_3RD;
    public static int RAID_RANKING_4TH;
    public static int RAID_RANKING_5TH;
    public static int RAID_RANKING_6TH;
    public static int RAID_RANKING_7TH;
    public static int RAID_RANKING_8TH;
    public static int RAID_RANKING_9TH;
    public static int RAID_RANKING_10TH;
    public static int RAID_RANKING_UP_TO_50TH;
    public static int RAID_RANKING_UP_TO_100TH;
    public static int CLAN_LEVEL_6_COST;
    public static int CLAN_LEVEL_7_COST;
    public static int CLAN_LEVEL_8_COST;
    public static int CLAN_LEVEL_9_COST;
    public static int CLAN_LEVEL_10_COST;
    public static int CLAN_LEVEL_11_COST;
    public static int CLAN_LEVEL_6_REQUIREMENT;
    public static int CLAN_LEVEL_7_REQUIREMENT;
    public static int CLAN_LEVEL_8_REQUIREMENT;
    public static int CLAN_LEVEL_9_REQUIREMENT;
    public static int CLAN_LEVEL_10_REQUIREMENT;
    public static int CLAN_LEVEL_11_REQUIREMENT;
    public static boolean ALLOW_WYVERN_ALWAYS;
    public static boolean ALLOW_WYVERN_DURING_SIEGE;
    public static boolean ALLOW_MOUNTS_DURING_SIEGE;

    public static void load() {
        final ConfigReader config = new ConfigReader(FEATURE_CONFIG_FILE);
        CH_BUFF_FREE = config.getBoolean("AltClanHallMpBuffFree", false);
        SIEGE_HOUR_LIST = new ArrayList<>();
        for (String hour : config.getString("SiegeHourList", "").split(",")) {
            if (StringUtils.isNumeric(hour)) {
                SIEGE_HOUR_LIST.add(Integer.parseInt(hour));
            }
        }
        FS_UPDATE_FRQ = config.getPositiveInt("FortressPeriodicUpdateFrequency", 360);
        FS_BLOOD_OATH_COUNT = config.getInt("FortressBloodOathCount", 1);
        FS_MAX_SUPPLY_LEVEL = config.getInt("FortressMaxSupplyLevel", 6);
        FS_FEE_FOR_CASTLE = config.getInt("FortressFeeForCastle", 25000);
        FS_MAX_OWN_TIME = config.getInt("FortressMaximumOwnTime", 168);
        ALT_SEVENSIGNS_OPEN_CATACUMBS = config.getBoolean("AltOpenCatacumbs", false);
        ALT_SEVENSIGNS_OPEN_NECROPOLIS = config.getBoolean("AltOpenNecropolis", false);
        ALT_GAME_CASTLE_DAWN = config.getBoolean("AltCastleForDawn", true);
        ALT_GAME_CASTLE_DUSK = config.getBoolean("AltCastleForDusk", true);
        ALT_FESTIVAL_MIN_PLAYER = config.getInt("AltFestivalMinPlayer", 5);
        ALT_MAXIMUM_PLAYER_CONTRIB = config.getInt("AltMaxPlayerContrib", 1000000);
        ALT_FESTIVAL_MANAGER_START = config.getLong("AltFestivalManagerStart", 120000);
        ALT_FESTIVAL_LENGTH = config.getLong("AltFestivalLength", 1080000);
        ALT_FESTIVAL_CYCLE_LENGTH = config.getPositiveLong("AltFestivalCycleLength", 2280000);
        ALT_FESTIVAL_FIRST_SPAWN = config.getLong("AltFestivalFirstSpawn", 120000);
        ALT_FESTIVAL_FIRST_SWARM = config.getLong("AltFestivalFirstSwarm", 300000);
        ALT_FESTIVAL_SECOND_SPAWN = config.getLong("AltFestivalSecondSpawn", 540000);
        ALT_FESTIVAL_SECOND_SWARM = config.getLong("AltFestivalSecondSwarm", 720000);
        ALT_FESTIVAL_CHEST_SPAWN = config.getLong("AltFestivalChestSpawn", 900000);
        ALT_SIEGE_DAWN_GATES_PDEF_MULT = config.getDouble("AltDawnGatesPdefMult", 1.1);
        ALT_SIEGE_DUSK_GATES_PDEF_MULT = config.getDouble("AltDuskGatesPdefMult", 0.8);
        ALT_SIEGE_DAWN_GATES_MDEF_MULT = config.getDouble("AltDawnGatesMdefMult", 1.1);
        ALT_SIEGE_DUSK_GATES_MDEF_MULT = config.getDouble("AltDuskGatesMdefMult", 0.8);
        ALT_STRICT_SEVENSIGNS = config.getBoolean("StrictSevenSigns", true);
        SSQ_DAWN_TICKET_QUANTITY = config.getInt("SevenSignsDawnTicketQuantity", 300);
        SSQ_DAWN_TICKET_PRICE = config.getInt("SevenSignsDawnTicketPrice", 1000);
        SSQ_DAWN_TICKET_BUNDLE = config.getInt("SevenSignsDawnTicketBundle", 10);
        SSQ_MANORS_AGREEMENT_ID = config.getInt("SevenSignsManorsAgreementId", 6388);
        SSQ_JOIN_DAWN_ADENA_FEE = config.getInt("SevenSignsJoinDawnFee", 50000);
        TAKE_FORT_POINTS = config.getInt("TakeFortPoints", 200);
        LOOSE_FORT_POINTS = config.getInt("LooseFortPoints", 0);
        TAKE_CASTLE_POINTS = config.getInt("TakeCastlePoints", 1500);
        LOOSE_CASTLE_POINTS = config.getInt("LooseCastlePoints", 3000);
        CASTLE_DEFENDED_POINTS = config.getInt("CastleDefendedPoints", 750);
        FESTIVAL_WIN_POINTS = config.getInt("FestivalOfDarknessWin", 200);
        HERO_POINTS = config.getInt("HeroPoints", 1000);
        ROYAL_GUARD_COST = config.getInt("CreateRoyalGuardCost", 5000);
        KNIGHT_UNIT_COST = config.getInt("CreateKnightUnitCost", 10000);
        KNIGHT_REINFORCE_COST = config.getInt("ReinforceKnightUnitCost", 5000);
        BALLISTA_POINTS = config.getInt("KillBallistaPoints", 30);
        BLOODALLIANCE_POINTS = config.getInt("BloodAlliancePoints", 500);
        BLOODOATH_POINTS = config.getInt("BloodOathPoints", 200);
        KNIGHTSEPAULETTE_POINTS = config.getInt("KnightsEpaulettePoints", 20);
        REPUTATION_SCORE_PER_KILL = config.getInt("ReputationScorePerKill", 1);
        JOIN_ACADEMY_MIN_REP_SCORE = config.getInt("CompleteAcademyMinPoints", 190);
        JOIN_ACADEMY_MAX_REP_SCORE = config.getInt("CompleteAcademyMaxPoints", 650);
        RAID_RANKING_1ST = config.getInt("1stRaidRankingPoints", 1250);
        RAID_RANKING_2ND = config.getInt("2ndRaidRankingPoints", 900);
        RAID_RANKING_3RD = config.getInt("3rdRaidRankingPoints", 700);
        RAID_RANKING_4TH = config.getInt("4thRaidRankingPoints", 600);
        RAID_RANKING_5TH = config.getInt("5thRaidRankingPoints", 450);
        RAID_RANKING_6TH = config.getInt("6thRaidRankingPoints", 350);
        RAID_RANKING_7TH = config.getInt("7thRaidRankingPoints", 300);
        RAID_RANKING_8TH = config.getInt("8thRaidRankingPoints", 200);
        RAID_RANKING_9TH = config.getInt("9thRaidRankingPoints", 150);
        RAID_RANKING_10TH = config.getInt("10thRaidRankingPoints", 100);
        RAID_RANKING_UP_TO_50TH = config.getInt("UpTo50thRaidRankingPoints", 25);
        RAID_RANKING_UP_TO_100TH = config.getInt("UpTo100thRaidRankingPoints", 12);
        CLAN_LEVEL_6_COST = config.getInt("ClanLevel6Cost", 5000);
        CLAN_LEVEL_7_COST = config.getInt("ClanLevel7Cost", 10000);
        CLAN_LEVEL_8_COST = config.getInt("ClanLevel8Cost", 20000);
        CLAN_LEVEL_9_COST = config.getInt("ClanLevel9Cost", 40000);
        CLAN_LEVEL_10_COST = config.getInt("ClanLevel10Cost", 40000);
        CLAN_LEVEL_11_COST = config.getInt("ClanLevel11Cost", 75000);
        CLAN_LEVEL_6_REQUIREMENT = config.getInt("ClanLevel6Requirement", 30);
        CLAN_LEVEL_7_REQUIREMENT = config.getInt("ClanLevel7Requirement", 50);
        CLAN_LEVEL_8_REQUIREMENT = config.getInt("ClanLevel8Requirement", 80);
        CLAN_LEVEL_9_REQUIREMENT = config.getInt("ClanLevel9Requirement", 120);
        CLAN_LEVEL_10_REQUIREMENT = config.getInt("ClanLevel10Requirement", 140);
        CLAN_LEVEL_11_REQUIREMENT = config.getInt("ClanLevel11Requirement", 170);
        ALLOW_WYVERN_ALWAYS = config.getBoolean("AllowRideWyvernAlways", false);
        ALLOW_WYVERN_DURING_SIEGE = config.getBoolean("AllowRideWyvernDuringSiege", true);
        ALLOW_MOUNTS_DURING_SIEGE = config.getBoolean("AllowRideMountsDuringSiege", false);
    }
}
