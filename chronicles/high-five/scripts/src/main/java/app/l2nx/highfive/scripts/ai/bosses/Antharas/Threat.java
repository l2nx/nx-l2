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
package app.l2nx.highfive.scripts.ai.bosses.Antharas;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import java.util.Arrays;
import java.util.Comparator;

/** The three players Antharas is angriest at, apart from the hate every monster keeps. */
final class Threat {
    private static final int MAX_DISTANCE = 9_000;
    private static final int AFTER_A_SKILL = 500;

    private final Rival[] rivals = {new Rival(), new Rival(), new Rival()};

    private static final class Rival {
        /** The handle of the player, 0 for nobody. */
        private int player;

        private int hate;
    }

    /** Somebody new takes the place of the weakest. */
    void add(Player attacker, int threat) {
        final Rival known = Arrays.stream(rivals)
                .filter(rival -> rival.player == attacker.getObjectId())
                .findFirst()
                .orElse(null);
        if ((known != null) && (known.hate >= (threat + 1_000))) {
            return;
        }

        final Rival rival =
                known != null ? known : Arrays.stream(rivals).min(byHate()).orElseThrow();
        rival.player = attacker.getObjectId();
        rival.hate = threat + ClockBridge.random().nextInt(3_000);
    }

    void fade() {
        for (Rival rival : rivals) {
            if (rival.hate > 10) {
                rival.hate -= ClockBridge.random().nextInt(10);
            }
        }
    }

    /**
     * Mostly calms the boss towards the one it returns, so that the next skill meets somebody else.
     *
     * @return {@code null} when nobody of them is near and alive
     */
    Player strongest(Npc boss) {
        for (Rival rival : rivals) {
            final Player player = World.getPlayer(rival.player);
            if ((player == null) || player.isDead() || (boss.calculateDistance3D(player) > MAX_DISTANCE)) {
                rival.hate = 0;
            }
        }

        final Rival strongest = Arrays.stream(rivals).max(byHate()).orElseThrow();
        if (strongest.hate <= 0) {
            return null;
        }
        if (ClockBridge.random().nextInt(100) < 70) {
            strongest.hate = AFTER_A_SKILL;
        }
        return World.getPlayer(strongest.player);
    }

    private static Comparator<Rival> byHate() {
        return Comparator.comparingInt(rival -> rival.hate);
    }
}
