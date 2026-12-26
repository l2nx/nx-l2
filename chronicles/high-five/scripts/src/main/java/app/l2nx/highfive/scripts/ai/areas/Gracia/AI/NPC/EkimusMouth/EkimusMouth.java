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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.EkimusMouth;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.gracia.SeedOfInfinityStageBegan;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class EkimusMouth implements Script {
    private static final int OPEN_MOUTH = 32537;
    private static final int CLOSED_MOUTH = 32538;

    private static final List<Location> PLACES = List.of(
            new Location(-182996, 206510, -12896, 40959),
            new Location(-183002, 205944, -12896, 24576),
            new Location(-183589, 206510, -12896, 57343),
            new Location(-183586, 205947, -12896, 8192));

    private static final int HALLS_ATTACKED = 1;
    private static final int HALLS_DEFENDED = 4;

    private final SeedOfInfinity seedOfInfinity;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> show(seedOfInfinity.stage()));
        on.happened(SeedOfInfinityStageBegan.class, began -> show(began.stage()));
        on.npc(OPEN_MOUTH)
                .firstTalk("32537.htm")
                .link("hos_enter", click -> showTheWay(click, "32537-1.htm", "32537-2.htm"))
                .link("hoe_enter", click -> showTheWay(click, "32537-3.htm", "32537-4.htm"));
    }

    private void show(int stage) {
        Stream.of(OPEN_MOUTH, CLOSED_MOUTH)
                .flatMap(kind -> spawns.findAll(kind).stream())
                .forEach(spawns::despawn);
        final int kind = (stage == HALLS_ATTACKED) || (stage == HALLS_DEFENDED) ? OPEN_MOUTH : CLOSED_MOUTH;
        PLACES.forEach(place -> spawns.spawn(kind, place));
    }

    private void showTheWay(Click click, String attackPage, String defencePage) {
        switch (seedOfInfinity.stage()) {
            case HALLS_ATTACKED -> click.open(attackPage);
            case HALLS_DEFENDED -> click.open(defencePage);
            default -> {
                // The page was opened before the stage changed: the mouth is closed by now.
            }
        }
    }
}
