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
package app.l2nx.highfive.scripts.quests.Q00053_LinnaeusSpecialBait;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.specialbait.SpecialBait;
import app.l2nx.highfive.scripts.quests.specialbait.SpecialBaitCourse;
import lombok.RequiredArgsConstructor;

/**
 * Linnaeus Special Bait (53)<br>
 * Original Jython script by Next and DooMita.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00053_LinnaeusSpecialBait implements Script {
    private static final SpecialBait BAIT = SpecialBait.builder()
            .questId(53)
            .fisherman(31577)
            .minLevel(60)
            .monster(20670) // Crimson Drake
            .ingredient(7624) // Crimson Drake Heart
            .lure(7613) // Flaming Fishing Lure
            .offerPage("31577-0.htm")
            .tooLowPage("31577-0a.html")
            .acceptPage("31577-1.htm")
            .collectPage("31577-4.html")
            .returnPage("31577-2.html")
            .handOverLink("31577-3.htm")
            .notEnoughPage("31577-5.html")
            .rewardPage("31577-3.htm")
            .build();

    private final SpecialBaitCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, BAIT);
    }
}
