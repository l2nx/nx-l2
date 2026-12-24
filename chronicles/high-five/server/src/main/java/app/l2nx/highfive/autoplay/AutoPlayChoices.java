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
package app.l2nx.highfive.autoplay;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.AutoPlaySettingsHolder;
import app.l2nx.highfive.entity.actor.holders.player.AutoUseSettingsHolder;

/** What a player has chosen for the automatic play: how to hunt, and what to use meanwhile. */
public final class AutoPlayChoices {
    private static final ComponentKey<Chosen> CHOSEN = ComponentKey.of(Chosen.class);

    private AutoPlayChoices() {}

    private record Chosen(AutoPlaySettingsHolder hunt, AutoUseSettingsHolder use) {}

    public static AutoPlaySettingsHolder huntOf(Player player) {
        return of(player).hunt();
    }

    public static AutoUseSettingsHolder useOf(Player player) {
        return of(player).use();
    }

    private static Chosen of(Player player) {
        final Chosen chosen = CHOSEN.get(player);
        if (chosen != null) {
            return chosen;
        }
        final Chosen unchanged = new Chosen(new AutoPlaySettingsHolder(), new AutoUseSettingsHolder());
        CHOSEN.attach(player, unchanged);
        return unchanged;
    }
}
