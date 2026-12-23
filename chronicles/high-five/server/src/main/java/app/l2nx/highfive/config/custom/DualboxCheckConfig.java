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
package app.l2nx.highfive.config.custom;

import app.l2nx.highfive.config.ConfigReader;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/**
 * This class loads all the custom dualbox check related configurations.
 * @author Mobius
 */
@Slf4j
public class DualboxCheckConfig {

    // File
    private static final String DUALBOX_CHECK_CONFIG_FILE = "./config/Custom/DualboxCheck.ini";

    // Constants
    public static int DUALBOX_CHECK_MAX_PLAYERS_PER_IP;
    public static int DUALBOX_CHECK_MAX_OLYMPIAD_PARTICIPANTS_PER_IP;
    public static int DUALBOX_CHECK_MAX_L2EVENT_PARTICIPANTS_PER_IP;
    public static int DUALBOX_CHECK_MAX_OFFLINEPLAY_PER_IP;
    public static int DUALBOX_CHECK_MAX_OFFLINEPLAY_PREMIUM_PER_IP;
    public static boolean DUALBOX_COUNT_OFFLINE_TRADERS;
    /** By address, as a connection tells it; less than 1 for no limit. */
    public static Map<String, Integer> DUALBOX_CHECK_WHITELIST;

    public static void load() {
        final ConfigReader config = new ConfigReader(DUALBOX_CHECK_CONFIG_FILE);
        DUALBOX_CHECK_MAX_PLAYERS_PER_IP = config.getInt("DualboxCheckMaxPlayersPerIP", 0);
        DUALBOX_CHECK_MAX_OLYMPIAD_PARTICIPANTS_PER_IP = config.getInt("DualboxCheckMaxOlympiadParticipantsPerIP", 0);
        DUALBOX_CHECK_MAX_L2EVENT_PARTICIPANTS_PER_IP = config.getInt("DualboxCheckMaxL2EventParticipantsPerIP", 0);
        DUALBOX_CHECK_MAX_OFFLINEPLAY_PER_IP = config.getInt("DualboxCheckMaxOfflinePlayPerIP", 0);
        DUALBOX_CHECK_MAX_OFFLINEPLAY_PREMIUM_PER_IP = config.getInt("DualboxCheckMaxOfflinePlayPremiumPerIP", 0);
        DUALBOX_COUNT_OFFLINE_TRADERS = config.getBoolean("DualboxCountOfflineTraders", false);
    }

    /**
     * Looks host names up, so never on the world loop: at the start and in the background part of a reload.
     *
     * @param refusesBadEntries for a reload; else a bad entry is skipped
     */
    public static Map<String, Integer> readWhitelist(boolean refusesBadEntries) {
        final Map<String, Integer> whitelist = new HashMap<>();
        for (String entry : new ConfigReader(DUALBOX_CHECK_CONFIG_FILE)
                .getString("DualboxCheckWhitelist", "127.0.0.1,0")
                .split(";")) {
            final String[] parts = entry.split(",");
            try {
                final int number = Integer.parseInt(parts.length == 2 ? parts[1].trim() : "");
                whitelist.put(InetAddress.getByName(parts[0].trim()).getHostAddress(), number == 0 ? -1 : number);
            } catch (UnknownHostException | NumberFormatException e) {
                final String reason = "DualboxCheckWhitelist in DualboxCheck.ini: '" + entry
                        + "' is not a known address and a number";
                if (refusesBadEntries) {
                    throw new IllegalArgumentException(reason, e);
                }
                log.warn("{}, it is skipped.", reason);
            }
        }
        return whitelist;
    }
}
