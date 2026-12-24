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
package app.l2nx.highfive.scripts.quests.Q00014_WhereaboutsOfTheArchaeologist;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.delivery.Delivery;
import app.l2nx.highfive.scripts.quests.delivery.DeliveryCourse;
import lombok.RequiredArgsConstructor;

/**
 * Whereabouts of the Archaeologist (14)<br>
 * Original Jython script by disKret.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00014_WhereaboutsOfTheArchaeologist implements Script {
    // NPCs
    private static final int LIESEL = 31263;
    private static final int GHOST_OF_ADVENTURER = 31538;

    // Item
    private static final int LETTER = 7253;

    private final DeliveryCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                Delivery.builder()
                        .questId(14)
                        .sender(LIESEL)
                        .receiver(GHOST_OF_ADVENTURER)
                        .item(LETTER)
                        .adena(136928)
                        .exp(325881)
                        .sp(32524)
                        .build());
    }
}
