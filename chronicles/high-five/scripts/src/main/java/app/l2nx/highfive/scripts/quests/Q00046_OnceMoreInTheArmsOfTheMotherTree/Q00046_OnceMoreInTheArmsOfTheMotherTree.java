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
package app.l2nx.highfive.scripts.quests.Q00046_OnceMoreInTheArmsOfTheMotherTree;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00007_ATripBegins.Q00007_ATripBegins;
import app.l2nx.highfive.scripts.quests.homesick.HomesickCourse;
import app.l2nx.highfive.scripts.quests.homesick.HomesickErrand;
import lombok.RequiredArgsConstructor;

/**
 * Once More In The Arms Of The Mother Tree (46)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00046_OnceMoreInTheArmsOfTheMotherTree implements Script {
    // Item
    private static final int SCROLL_OF_ESCAPE_ELVEN_VILLAGE = 7555;

    private final HomesickCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                HomesickErrand.builder()
                        .questId(46)
                        .firstTrip(Q00007_ATripBegins.class)
                        .scroll(SCROLL_OF_ESCAPE_ELVEN_VILLAGE)
                        .build());
    }
}
