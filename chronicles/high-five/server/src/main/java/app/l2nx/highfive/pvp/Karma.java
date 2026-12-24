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
package app.l2nx.highfive.pvp;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.xml.KarmaLossData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

/** What a murder brings, and how a murderer gets rid of it. The number itself every creature has. */
public final class Karma {
    /** Less than this goes with one death. */
    private static final int LITTLE = 200;

    private Karma() {}

    public static void addForAMurder(Player murderer, boolean ofASummon) {
        murderer.setKarma(murderer.getKarma() + ofAMurder(Kills.murders(murderer), ofASummon));
    }

    /** @param before the murders before this one */
    static int ofAMurder(int before, boolean ofASummon) {
        if (ofASummon) {
            return Math.min(10_800, (int) ((((before * 0.375) + 1) * 60) * 4) - 150);
        }
        if (before < 99) {
            return (int) ((((before * 0.5) + 1) * 60) * 12);
        }
        return before < 180 ? (int) ((((before * 0.125) + 37.75) * 60) * 12) : 43_200;
    }

    public static void workOff(Player player, long exp) {
        if (CursedHolders.isHolder(player) || (player.getKarma() <= 0) || player.isInsideZone(ZoneId.PVP)) {
            return;
        }
        final double worth = exp > 0 ? exp / RatesConfig.RATE_KARMA_LOST : -exp;
        final int lost = (int) (worth / KarmaLossData.getInstance().getModifier(player.getLevel()) / 30);
        if (lost > 0) {
            player.setKarma(player.getKarma() - lost);
            player.tell(MessageShown.builder(MessageKey.YOUR_KARMA_HAS_BEEN_CHANGED_TO_S1)
                    .number(player.getKarma())
                    .build());
        }
    }

    // TODO: replace this temporary karma reduction when the retail formula is implemented
    public static void takeForADeath(Player dead) {
        final int karma = dead.getKarma();
        if (karma > 0) {
            dead.setKarma(karma < LITTLE ? 0 : karma - (karma / 4));
        }
    }
}
