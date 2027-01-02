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
package app.l2nx.highfive.scripts.ai.areas.ForestOfTheDead;

import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.period.DayNightChanged;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * A raid boss who is there at night only.
 *
 * @author Mobius
 */
@RequiredArgsConstructor
public final class EilhalderVonHellmann implements Script {
    private static final int EILHALDER_VON_HELLMANN = 25328;
    private static final Location PLACE = new Location(59090, -42188, -3003);
    private static final Duration UNTIL_THE_NEXT_LOOK = Duration.ofSeconds(30);

    private final Timers timers;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        // The change that began this night was told before there was a script.
        on.whenLoaded(() -> follow(GameTime.isNight()));
        on.happened(DayNightChanged.class, change -> follow(change.night()));
    }

    private void follow(boolean night) {
        final Npc eilhalder = spawns.find(EILHALDER_VON_HELLMANN);
        if (!night) {
            if (eilhalder != null) {
                leave(eilhalder);
            }
        } else if ((eilhalder == null) || eilhalder.isDead()) {
            spawns.spawn(EILHALDER_VON_HELLMANN, PLACE);
        }
    }

    /** Once nobody fights him any more. */
    private void leave(Npc eilhalder) {
        if (eilhalder.isInCombat()) {
            timers.with(eilhalder).after(UNTIL_THE_NEXT_LOOK, () -> leave(eilhalder));
        } else {
            spawns.despawn(eilhalder);
        }
    }
}
