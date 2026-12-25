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
package app.l2nx.highfive.scripts.ai.areas.PaganTemple.PaganKeys;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/** Three of the monsters in the Pagan Temple carry the keys to its doors. */
@RequiredArgsConstructor
public final class PaganKeys implements Script {
    private static final int ANTEROOM_KEY = 8273;
    private static final int CHAPEL_KEY = 8274;
    private static final int KEY_OF_DARKNESS = 8275;
    private static final int CHANCE = 10;

    private static final Map<Integer, Integer> KEYS =
            Map.of(22140, ANTEROOM_KEY, 22142, CHAPEL_KEY, 22168, KEY_OF_DARKNESS);

    private final Drops drops;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        KEYS.forEach((monsterId, keyId) -> on.npc(monsterId).kill(kill -> leave(kill, keyId)));
    }

    private void leave(Kill kill, int keyId) {
        if (ClockBridge.random().nextInt(100) >= CHANCE) {
            return;
        }
        if (GameSettings.LOOT.get().auto().monsters()) {
            items.give(kill.player(), keyId, 1);
        } else {
            drops.drop(kill.npc(), kill.player(), keyId, 1);
        }
    }
}
