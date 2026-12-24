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
package app.l2nx.highfive.scripts.quests.Q10269_ToTheSeedOfDestruction;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.introduction.Introduction;
import app.l2nx.highfive.scripts.quests.introduction.IntroductionCourse;
import lombok.RequiredArgsConstructor;

/**
 * To the Seed of Destruction (10269)<br>
 * Original Jython script by Kerberos.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10269_ToTheSeedOfDestruction implements Script {
    // NPC
    private static final int ALLENOS = 32526;

    // Item
    private static final int INTRODUCTION = 13812;

    private final IntroductionCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                Introduction.builder()
                        .questId(10269)
                        .receiver(ALLENOS)
                        .letter(INTRODUCTION)
                        .rewardPage("32526-01.html")
                        .completedPage("32526-02.html")
                        .adena(29174)
                        .exp(176121)
                        .sp(7671)
                        .build());
    }
}
