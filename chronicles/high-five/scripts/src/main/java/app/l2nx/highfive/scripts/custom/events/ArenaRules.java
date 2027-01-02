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
package app.l2nx.highfive.scripts.custom.events;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import java.time.Duration;
import java.util.Map;
import java.util.function.Supplier;
import lombok.Builder;

/**
 * In which numbers and places one game of the arena differs from the others.
 *
 * @param manager who signs up, and in a game with sides gives buffs in the two bases
 * @param beginning the line with which the fight begins
 * @param gathering the wait in the arena before the fight
 * @param prize in adena: for the best, or for each of the winners
 * @param places where somebody comes and gets up: for both sides, or for {@link Team#NONE} in a game of everybody against everybody
 * @param lineInTheBaseOfTheEnemy how long it stays on the screen; {@code null} without sides
 */
@Builder(toBuilder = true)
public record ArenaRules(
        int manager,
        int reflection,
        ScriptText name,
        ScriptText beginning,
        Duration signUp,
        Duration gathering,
        Duration fight,
        int lowestLevel,
        long prize,
        Map<Team, Supplier<Location>> places,
        Duration lineInTheBaseOfTheEnemy) {
    boolean hasSides() {
        return places.containsKey(Team.BLUE);
    }

    /** A random point of one of these zones. A zone that is missing stops the start of the server. */
    public static Supplier<Location> somewhereIn(ScriptRegistration on, int... zoneIds) {
        for (int zoneId : zoneIds) {
            if (ZoneManager.getInstance().getZoneById(zoneId) == null) {
                on.mistake("no zone " + zoneId);
            }
        }
        return () -> ZoneManager.getInstance()
                .getZoneById(zoneIds[ClockBridge.random().nextInt(zoneIds.length)])
                .getZone()
                .getRandomPoint();
    }
}
