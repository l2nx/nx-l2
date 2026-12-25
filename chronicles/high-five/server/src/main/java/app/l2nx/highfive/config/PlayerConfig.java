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

/**
 * This class loads all the player related configurations.
 * @author Mobius
 */
public class PlayerConfig {

    // File
    private static final String PLAYER_CONFIG_FILE = "./config/Player.ini";

    // Constants
    public static boolean SUMMON_STORE_SKILL_COOLTIME;
    public static boolean RESTORE_SERVITOR_ON_RECONNECT;
    public static boolean RESTORE_PET_ON_RECONNECT;
    public static boolean ENABLE_VITALITY;
    public static boolean RECOVER_VITALITY_ON_RECONNECT;
    public static int STARTING_VITALITY_POINTS;
    public static boolean RAIDBOSS_USE_VITALITY;
    public static boolean NEVIT_ENABLED;
    public static int NEVIT_MAX_POINTS;
    public static int NEVIT_BONUS_EFFECT_TIME;
    public static int NEVIT_ADVENT_TIME;
    public static boolean NEVIT_IGNORE_ADVENT_TIME;

    public static void load() {
        final ConfigReader config = new ConfigReader(PLAYER_CONFIG_FILE);
        SUMMON_STORE_SKILL_COOLTIME = config.getBoolean("SummonStoreSkillCooltime", true);

        RESTORE_SERVITOR_ON_RECONNECT = config.getBoolean("RestoreServitorOnReconnect", true);
        RESTORE_PET_ON_RECONNECT = config.getBoolean("RestorePetOnReconnect", true);
        ENABLE_VITALITY = config.getBoolean("EnableVitality", true);
        RECOVER_VITALITY_ON_RECONNECT = config.getBoolean("RecoverVitalityOnReconnect", true);
        STARTING_VITALITY_POINTS = config.getInt("StartingVitalityPoints", 20000);
        RAIDBOSS_USE_VITALITY = config.getBoolean("RaidbossUseVitality", true);
        NEVIT_ENABLED = config.getBoolean("NevitEnabled", true);
        NEVIT_MAX_POINTS = config.getInt("NevitMaxPoints", 7200);
        NEVIT_BONUS_EFFECT_TIME = config.getInt("NevitBonusEffectTime", 180);
        NEVIT_ADVENT_TIME = config.getInt("NevitAdventTime", 14400);
        NEVIT_IGNORE_ADVENT_TIME = config.getBoolean("NevitIgnoreAdventTime", false);
    }
}
