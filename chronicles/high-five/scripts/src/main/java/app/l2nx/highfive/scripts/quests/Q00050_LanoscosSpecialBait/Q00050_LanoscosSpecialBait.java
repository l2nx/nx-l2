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
package app.l2nx.highfive.scripts.quests.Q00050_LanoscosSpecialBait;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.specialbait.SpecialBait;
import app.l2nx.highfive.scripts.quests.specialbait.SpecialBaitCourse;
import lombok.RequiredArgsConstructor;

/**
 * Lanosco's Special Bait (50)<br>
 * Original Jython script by Kilkenny.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00050_LanoscosSpecialBait implements Script {
    private static final SpecialBait BAIT = SpecialBait.builder()
            .questId(50)
            .fisherman(31570)
            .minLevel(27)
            .monster(21026) // Singing Wind
            .ingredient(7621) // Essence of Wind
            .lure(7610) // Wind Fishing Lure
            .offerPage("31570-01.htm")
            .tooLowPage("31570-02.html")
            .acceptPage("31570-03.htm")
            .collectPage("31570-05.html")
            .returnPage("31570-04.html")
            .handOverLink("31570-07.html")
            .notEnoughPage("31570-07.html")
            .rewardPage("31570-06.htm")
            .build();

    private final SpecialBaitCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, BAIT);
    }
}
