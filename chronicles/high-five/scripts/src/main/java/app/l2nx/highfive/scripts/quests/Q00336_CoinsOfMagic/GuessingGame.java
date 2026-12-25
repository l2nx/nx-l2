/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00336_CoinsOfMagic;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A collector hides three coins, and in each try the player names the colours of all three, one after the other. A
 * player has one game at a time: the next one, with whomever, takes the place of an open one.
 */
@RequiredArgsConstructor
final class GuessingGame {
    static final int COINS = 3;

    enum Colour {
        GOLD,
        SILVER,
        BLOOD
    }

    /** The NPC id of the collector. */
    private static final QuestCounter PLAYS_WITH = QuestCounter.named("playsWith");
    /** The item id of the coin the player can win. */
    private static final QuestCounter PRIZE = QuestCounter.named("prizeOfTheGame");
    /** The game is over with the last one. */
    private static final QuestCounter TRIES_LEFT = QuestCounter.named("triesLeft");
    /** A digit for each coin: 1 for gold, 2 for silver, 3 for blood. */
    private static final QuestCounter HIDDEN_COINS = QuestCounter.named("hiddenCoins");
    /** As the hidden ones, those of this try so far. */
    private static final QuestCounter NAMED_COINS = QuestCounter.named("namedCoins");
    /** As the hidden ones, 0 before the first try is over. */
    private static final QuestCounter LAST_TRY = QuestCounter.named("lastTry");

    /** The first two of the hidden coins in the order of the pages that tell them; they repeat for each third coin. */
    private static final List<Integer> ORDER_OF_THE_PAGES = List.of(11, 12, 21, 22, 33, 13, 23, 31, 32);

    private static final int FIRST_REVEALING_PAGE = 23;

    private final QuestProgress progress;
    private final int npc;

    boolean isOpen() {
        return (progress.get(PLAYS_WITH) == npc) && (progress.get(TRIES_LEFT) > 0);
    }

    int prize() {
        return progress.get(PRIZE);
    }

    void begin(int prize, int tries) {
        int hidden = 0;
        for (int coin = 0; coin < COINS; coin++) {
            hidden = (10 * hidden) + ClockBridge.random().nextInt(Colour.values().length) + 1;
        }
        progress.set(PLAYS_WITH, npc);
        progress.set(PRIZE, prize);
        progress.set(TRIES_LEFT, tries);
        progress.set(HIDDEN_COINS, hidden);
        progress.set(NAMED_COINS, 0);
        progress.set(LAST_TRY, 0);
    }

    /**
     * Only in an open game. A coin named out of its turn does not count.
     *
     * @param turn from 0
     * @return whether the player has found all of them now, which ends the game
     */
    boolean name(int turn, Colour colour) {
        final int before = progress.get(NAMED_COINS);
        if (turn != numberOf(before)) {
            return false;
        }

        final int named = (10 * before) + colour.ordinal() + 1;
        if (numberOf(named) < COINS) {
            progress.set(NAMED_COINS, named);
            return false;
        }

        final boolean isFound = named == progress.get(HIDDEN_COINS);
        progress.set(NAMED_COINS, 0);
        progress.set(LAST_TRY, named);
        progress.set(TRIES_LEFT, isFound ? 0 : progress.get(TRIES_LEFT) - 1);
        return isFound;
    }

    private static int numberOf(int coins) {
        return coins == 0 ? 0 : String.valueOf(coins).length();
    }

    /** The question the player has to answer, or after the last try what was hidden. */
    String page() {
        return npc + "-" + numberOfThePage() + ".html";
    }

    private int numberOfThePage() {
        final int hidden = progress.get(HIDDEN_COINS);
        if (progress.get(TRIES_LEFT) == 0) {
            return FIRST_REVEALING_PAGE
                    + (((hidden % 10) - 1) * ORDER_OF_THE_PAGES.size())
                    + ORDER_OF_THE_PAGES.indexOf(hidden / 10);
        }

        final int named = progress.get(NAMED_COINS);
        final int lastTry = progress.get(LAST_TRY);
        return switch (numberOf(named)) {
            case 1 -> 13 + named;
            case 2 -> 16 + (named % 10);
            default -> lastTry == 0 ? 11 : pageAfter(countRight(lastTry, hidden));
        };
    }

    private static int countRight(int tried, int hidden) {
        int right = 0;
        for (int digit = 1; digit <= 100; digit *= 10) {
            if ((tried / digit % 10) == (hidden / digit % 10)) {
                right++;
            }
        }
        return right;
    }

    private static int pageAfter(int right) {
        return switch (right) {
            case 0 -> 52;
            case 1 -> 50;
            default -> 51;
        };
    }
}
