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
package app.l2nx.highfive.scripts.quests.Q10268_ToTheSeedOfInfinity;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.introduction.Introduction;
import app.l2nx.highfive.scripts.quests.introduction.IntroductionCourse;
import lombok.RequiredArgsConstructor;

/**
 * To the Seed of Infinity (10268)<br>
 * Original Jython script by Kerberos.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10268_ToTheSeedOfInfinity implements Script {
    // NPC
    private static final int TEPIOS = 32603;

    // Item
    private static final int INTRODUCTION = 13811;

    private final IntroductionCourse course;

    @Override
    public void register(ScriptRegistration on) {
        // The pages of Tepios carry another number than Tepios.
        course.register(
                on,
                Introduction.builder()
                        .questId(10268)
                        .receiver(TEPIOS)
                        .letter(INTRODUCTION)
                        .rewardPage("32530-01.html")
                        .completedPage("32530-02.html")
                        .adena(16671)
                        .exp(100640)
                        .sp(10098)
                        .build());
    }
}
