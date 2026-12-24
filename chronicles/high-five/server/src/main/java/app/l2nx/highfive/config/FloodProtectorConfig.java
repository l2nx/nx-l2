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

import java.util.List;
import lombok.extern.slf4j.Slf4j;

/** How many ticks of 100 ms lie at least between two of one action of a client, 0 for no limit. */
@Slf4j
public class FloodProtectorConfig {
    private static final String FILE = "./config/FloodProtector.ini";
    private static final String INTERVAL = "Interval";

    public static int USE_ITEM;
    public static int ROLL_DICE;
    public static int ITEM_PET_SUMMON;
    public static int HERO_VOICE;
    public static int GLOBAL_CHAT;
    public static int SUBCLASS;
    public static int DROP_ITEM;
    public static int SERVER_BYPASS;
    public static int MULTISELL;
    public static int TRANSACTION;
    public static int MANUFACTURE;
    public static int CHARACTER_SELECT;
    public static int ITEM_AUCTION;
    public static int PLAYER_ACTION;

    public static void load() {
        final ConfigReader config = new ConfigReader(FILE);
        USE_ITEM = interval(config, "UseItem", 4);
        ROLL_DICE = interval(config, "RollDice", 42);
        ITEM_PET_SUMMON = interval(config, "ItemPetSummon", 16);
        HERO_VOICE = interval(config, "HeroVoice", 100);
        GLOBAL_CHAT = interval(config, "GlobalChat", 5);
        SUBCLASS = interval(config, "Subclass", 20);
        DROP_ITEM = interval(config, "DropItem", 10);
        SERVER_BYPASS = interval(config, "ServerBypass", 5);
        MULTISELL = interval(config, "MultiSell", 1);
        TRANSACTION = interval(config, "Transaction", 10);
        MANUFACTURE = interval(config, "Manufacture", 3);
        CHARACTER_SELECT = interval(config, "CharacterSelect", 30);
        ITEM_AUCTION = interval(config, "ItemAuction", 9);
        PLAYER_ACTION = interval(config, "PlayerAction", 3);
        reportOldKeys(config);
    }

    private static int interval(ConfigReader config, String action, int defaultTicks) {
        return config.getInt("FloodProtector" + action + INTERVAL, defaultTicks);
    }

    /** A file from before still asks for punishments and a log of its own, which are gone. */
    private static void reportOldKeys(ConfigReader config) {
        final List<String> old = config.getStringPropertyNames().stream()
                .filter(key -> !key.endsWith(INTERVAL))
                .sorted()
                .toList();
        if (!old.isEmpty()) {
            log.warn("{} settings of {} do nothing any more, only the intervals are read: {}", old.size(), FILE, old);
        }
    }
}
