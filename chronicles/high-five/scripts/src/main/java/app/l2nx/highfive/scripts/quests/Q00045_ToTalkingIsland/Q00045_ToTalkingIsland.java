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
package app.l2nx.highfive.scripts.quests.Q00045_ToTalkingIsland;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00006_StepIntoTheFuture.Q00006_StepIntoTheFuture;
import app.l2nx.highfive.scripts.quests.homesick.HomesickCourse;
import app.l2nx.highfive.scripts.quests.homesick.HomesickErrand;
import lombok.RequiredArgsConstructor;

/**
 * To Talking Island (45)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00045_ToTalkingIsland implements Script {
    // Item
    private static final int SCROLL_OF_ESCAPE_TALKING_ISLAND_VILLAGE = 7554;

    private final HomesickCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                HomesickErrand.builder()
                        .questId(45)
                        .firstTrip(Q00006_StepIntoTheFuture.class)
                        .scroll(SCROLL_OF_ESCAPE_TALKING_ISLAND_VILLAGE)
                        .build());
    }
}
