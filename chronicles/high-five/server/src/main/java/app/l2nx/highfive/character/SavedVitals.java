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
package app.l2nx.highfive.character;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.TimeUnit;

/** With what CP, HP and MP a character has left the game: what is worn and the effects change them on the way in. */
public final class SavedVitals {
    private static final ComponentKey<Saved> SAVED = ComponentKey.of(Saved.class);
    private static final int UNTIL_GIVEN_BACK_MILLIS = 300;

    private SavedVitals() {}

    private record Saved(double cp, double hp, double mp) {}

    public static void keep(Player player, double cp, double hp, double mp) {
        SAVED.attach(player, new Saved(cp, hp, mp));
    }

    /** Once everything else of the entry is done. */
    public static void giveBackSoon(Player player) {
        WorldPartition.loop().schedule(() -> giveBack(player), UNTIL_GIVEN_BACK_MILLIS, TimeUnit.MILLISECONDS);
    }

    private static void giveBack(Player player) {
        final Saved saved = SAVED.require(player);
        Health.setHp(player, saved.hp());
        Health.setMp(player, saved.mp());
        Health.setCp(player, saved.cp());
        SAVED.detach(player);
    }
}
