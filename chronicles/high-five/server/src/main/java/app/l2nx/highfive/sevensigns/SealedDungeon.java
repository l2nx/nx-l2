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
package app.l2nx.highfive.sevensigns;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;

/** The dungeons behind the gatekeeper ziggurats, each under a seal. */
@RequiredArgsConstructor
public enum SealedDungeon {
    NECROPOLIS(SevenSigns.SEAL_AVARICE, SevenSignsSettings::necropolisesAlwaysOpen),
    CATACOMB(SevenSigns.SEAL_GNOSIS, SevenSignsSettings::catacombsAlwaysOpen);

    /** What the gate of a dungeon answers a player. */
    public enum Answer {
        COME_IN,
        ONLY_DAWN,
        ONLY_DUSK,
        /** The player has joined neither side. */
        ONLY_A_SIDE
    }

    private final int seal;
    private final Predicate<SevenSignsSettings> alwaysOpen;

    /**
     * While the seals are judged, the gate lets in only the side that has won and holds the seal, and after a draw each
     * side. A login into a dungeon goes by {@link SevenSigns#refusalOfTheDungeon} instead.
     */
    public Answer ask(SevenSigns signs, Player player) {
        if (alwaysOpen.test(GameSettings.SEVEN_SIGNS.get())) {
            return Answer.COME_IN;
        }
        final int side = signs.getPlayerCabal(player.getObjectId());
        final int winner = signs.getCabalHighestScore();
        if (!signs.isSealValidationPeriod() || (winner == SevenSigns.CABAL_NULL)) {
            return side == SevenSigns.CABAL_NULL ? Answer.ONLY_A_SIDE : Answer.COME_IN;
        }
        if ((side == winner) && (signs.getSealOwner(seal) == winner)) {
            return Answer.COME_IN;
        }
        return winner == SevenSigns.CABAL_DAWN ? Answer.ONLY_DAWN : Answer.ONLY_DUSK;
    }
}
