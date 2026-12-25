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
package app.l2nx.highfive.movement;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import java.time.Duration;

/** A player who has just spoken to an NPC stands for a while, when the server is set so. */
public final class TalkPause {
    private static final ComponentKey<Pause> PAUSE = ComponentKey.of(Pause.class);

    private TalkPause() {}

    private record Pause(long until) {}

    public static void begin(Player player) {
        final Duration lasts = GameSettings.TALK_PAUSE.get().lasts();
        if (lasts.isPositive()) {
            PAUSE.attach(player, new Pause(ClockBridge.gameMillis() + lasts.toMillis()));
        }
    }

    /** Never a game master. */
    public static boolean holds(Player player) {
        final Pause pause = PAUSE.get(player);
        if (pause == null) {
            return false;
        }
        if (pause.until() <= ClockBridge.gameMillis()) {
            PAUSE.detach(player);
            return false;
        }
        return !player.isGM();
    }
}
