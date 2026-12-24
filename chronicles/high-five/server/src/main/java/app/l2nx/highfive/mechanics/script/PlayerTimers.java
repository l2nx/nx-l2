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
package app.l2nx.highfive.mechanics.script;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import java.util.ArrayList;
import java.util.List;

/** The timers of all quests that run for a player. They end when the player leaves the game. */
public final class PlayerTimers {
    private static final ComponentKey<Running> RUNNING = ComponentKey.of(Running.class);

    private PlayerTimers() {}

    private record Running(List<QuestTimer> timers) {}

    static void add(Player player, QuestTimer timer) {
        Running running = RUNNING.get(player);
        if (running == null) {
            running = new Running(new ArrayList<>());
            RUNNING.attach(player, running);
        }
        running.timers().add(timer);
    }

    static void remove(Player player, QuestTimer timer) {
        final Running running = RUNNING.get(player);
        if (running != null) {
            running.timers().remove(timer);
        }
    }

    public static void stopAll(Player player) {
        final Running running = RUNNING.get(player);
        if (running != null) {
            RUNNING.detach(player);
            running.timers().forEach(QuestTimer::cancelTask);
        }
    }
}
