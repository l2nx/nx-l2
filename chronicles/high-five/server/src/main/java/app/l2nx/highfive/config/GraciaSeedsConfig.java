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
package app.l2nx.highfive.config;

import java.time.DayOfWeek;

/**
 * This class loads all the Gracia seed related configurations.
 * @author Mobius
 */
public class GraciaSeedsConfig {
    // File
    private static final String GRACIA_SEEDS_CONFIG_FILE = "./config/GraciaSeeds.ini";

    // Constants
    public static int SOD_TIAT_KILL_COUNT;
    public static long SOD_STAGE_2_LENGTH;
    public static int MIN_TIAT_PLAYERS;
    public static int MAX_TIAT_PLAYERS;
    public static int MIN_TIAT_LEVEL;
    public static int SOI_COHEMENES_KILL_COUNT;
    public static int SOI_EKIMUS_KILL_COUNT;
    public static int SOI_EROSION_DEFENCE_COUNT;
    public static DayOfWeek SOI_CYCLE_DAY;
    public static int SOI_CYCLE_HOUR;
    public static int EROSION_ATTACK_MIN_PLAYERS;
    public static int EROSION_ATTACK_MAX_PLAYERS;
    public static int EROSION_DEFENCE_MIN_PLAYERS;
    public static int EROSION_DEFENCE_MAX_PLAYERS;
    public static int HEART_ATTACK_MIN_PLAYERS;
    public static int HEART_ATTACK_MAX_PLAYERS;
    public static int HEART_DEFENCE_MIN_PLAYERS;
    public static int HEART_DEFENCE_MAX_PLAYERS;
    public static int EROSION_DEFENCE_UNDEAD;
    public static int EROSION_DEFENCE_UNDEAD_INTERVAL;
    public static int HEART_DEFENCE_DEVOURER_INTERVAL;
    public static int HEART_DEFENCE_DEVOURER_DELAY;
    public static int HEART_DEFENCE_DEVOURER_LIMIT;

    public static void load() {
        final ConfigReader config = new ConfigReader(GRACIA_SEEDS_CONFIG_FILE);
        SOD_TIAT_KILL_COUNT = config.getInt("TiatKillCountForNextState", 10);
        SOD_STAGE_2_LENGTH = config.getLong("Stage2Length", 720) * 60000;
        MIN_TIAT_PLAYERS = config.getInt("MinPlayers", 36);
        MAX_TIAT_PLAYERS = config.getInt("MaxPlayers", 45);
        MIN_TIAT_LEVEL = config.getInt("MinLevel", 75);
        SOI_COHEMENES_KILL_COUNT = config.getInt("CohemenesKillCount", 10);
        SOI_EKIMUS_KILL_COUNT = config.getInt("EkimusKillCount", 5);
        SOI_EROSION_DEFENCE_COUNT = config.getInt("ErosionDefenceCount", 10);
        SOI_CYCLE_DAY = config.getEnum("CycleDay", DayOfWeek.class, DayOfWeek.MONDAY);
        SOI_CYCLE_HOUR = config.getInt("CycleHour", 12);
        EROSION_ATTACK_MIN_PLAYERS = config.getInt("MinEroAttPlayers", 18);
        EROSION_ATTACK_MAX_PLAYERS = config.getInt("MaxEroAttPlayers", 27);
        EROSION_DEFENCE_MIN_PLAYERS = config.getInt("MinEroDefPlayers", 18);
        EROSION_DEFENCE_MAX_PLAYERS = config.getInt("MaxEroDefPlayers", 27);
        HEART_ATTACK_MIN_PLAYERS = config.getInt("MinHeaAttPlayers", 18);
        HEART_ATTACK_MAX_PLAYERS = config.getInt("MaxHeaAttPlayers", 27);
        HEART_DEFENCE_MIN_PLAYERS = config.getInt("MinHeaDefPlayers", 18);
        HEART_DEFENCE_MAX_PLAYERS = config.getInt("MaxHeaDefPlayers", 27);
        EROSION_DEFENCE_UNDEAD = config.getInt("ErosionDefenceUndead", 1);
        EROSION_DEFENCE_UNDEAD_INTERVAL = config.getInt("ErosionDefenceUndeadInterval", 60);
        HEART_DEFENCE_DEVOURER_INTERVAL = config.getInt("HeartDefenceDevourerInterval", 60);
        HEART_DEFENCE_DEVOURER_DELAY = config.getInt("HeartDefenceDevourerDelay", 10);
        HEART_DEFENCE_DEVOURER_LIMIT = config.getInt("HeartDefenceDevourerLimit", 20);
    }
}
