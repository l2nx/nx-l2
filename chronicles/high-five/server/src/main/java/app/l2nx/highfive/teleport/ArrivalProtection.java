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
package app.l2nx.highfive.teleport;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;

/** Lasts for the time of its setting, or until the player does something. */
@RequiredArgsConstructor
public enum ArrivalProtection {
    /** Monsters leave the player alone, and nothing hurts its summon. */
    SPAWN(TeleportSettings.Protection::afterEntry),
    /** Nothing hurts the player. */
    TELEPORT(TeleportSettings.Protection::afterTeleport);

    private static final ComponentKey<Ends> ENDS = ComponentKey.of(Ends.class);

    private final Function<TeleportSettings.Protection, Duration> length;

    private static final class Ends {
        private final Map<ArrivalProtection, Long> atMillis = new EnumMap<>(ArrivalProtection.class);
    }

    public void begin(Player player) {
        Ends ends = ENDS.get(player);
        if (ends == null) {
            ends = new Ends();
            ENDS.attach(player, ends);
        }
        ends.atMillis.put(
                this,
                ClockBridge.gameMillis()
                        + length.apply(GameSettings.TELEPORT.get().protection()).toMillis());
    }

    public boolean isOn(Player player) {
        final Ends ends = ENDS.get(player);
        return (ends != null) && (ends.atMillis.getOrDefault(this, 0L) > ClockBridge.gameMillis());
    }

    public void end(Player player) {
        final Ends ends = ENDS.get(player);
        if (ends != null) {
            ends.atMillis.remove(this);
        }
    }
}
